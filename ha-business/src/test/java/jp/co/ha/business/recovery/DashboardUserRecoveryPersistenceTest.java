package jp.co.ha.business.recovery;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.mybatis.spring.boot.autoconfigure.MybatisAutoConfiguration;
import org.springframework.boot.cache.autoconfigure.CacheAutoConfiguration;
import org.springframework.boot.transaction.autoconfigure.TransactionAutoConfiguration;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.testcontainers.mysql.MySQLContainer;

import jp.co.ha.business.config.PasswordConfig;
import jp.co.ha.business.db.crud.DashboardUserRecoverySearchService;
import jp.co.ha.business.db.crud.impl.DashboardUserRecoveryCreateServiceImpl;
import jp.co.ha.business.db.crud.impl.DashboardUserRecoveryDeleteServiceImpl;
import jp.co.ha.business.db.crud.impl.DashboardUserRecoverySearchServiceImpl;
import jp.co.ha.business.db.crud.impl.DashboardUserRecoveryUpdateServiceImpl;
import jp.co.ha.business.recovery.service.DashboardUserRecoveryService;
import jp.co.ha.business.recovery.service.RecoveryMailQueueService;
import jp.co.ha.business.recovery.service.RecoveryMailQueueService.Delivery;
import jp.co.ha.business.recovery.service.impl.DashboardUserRecoveryServiceImpl;
import jp.co.ha.business.recovery.service.impl.RecoveryMailQueueServiceImpl;
import jp.co.ha.common.aws.AwsSesComponent.RecoveryDeliveryResult;
import jp.co.ha.common.crypt.AesCrypter;
import jp.co.ha.common.db.EntityCrypter;
import jp.co.ha.db.config.DbConfig;

import javax.sql.DataSource;

/**
 * MySQLで回復の競合制御、ロールバック、旧データの互換性と送信依頼の永続化を検証する。
 *
 * @version 1.0.0
 */
@Tag("integration")
@EnabledIfSystemProperty(named = "ha.mysql.integration", matches = "true")
public class DashboardUserRecoveryPersistenceTest {

    /** アプリケーション開発環境と同じエンジンを使うテスト専用DB */
    private static final MySQLContainer mysqlContainer = new MySQLContainer("mysql:9.7.4")
            .withDatabaseName("dashboard_user_recovery_test");
    /** マイグレーション適用済みの隔離されたDBに接続するデータソース */
    private static DriverManagerDataSource dataSource;

    /**
     * 旧方式の利用者とトークンを用意してから、新方式のマイグレーションを適用する。
     */
    @BeforeAll
    static void migrateFromPreviousSchema() {
        mysqlContainer.start();
        dataSource = new DriverManagerDataSource(mysqlContainer.getJdbcUrl(), mysqlContainer.getUsername(), mysqlContainer.getPassword());
        Flyway.configure().dataSource(dataSource).target(MigrationVersion.fromVersion("1.0.3"))
                .load().migrate();
        var jdbc = new JdbcTemplate(dataSource);
        // V1.0.3 時点では利用者のテーブル名はまだ USER。
        long seqUserId = 1L;
        jdbc.update("""
                INSERT INTO `USER`
                (SEQ_USER_ID, PASSWORD, MAIL_ADDRESS, PASSWORD_EXPIRE, API_KEY, REG_DATE, UPDATE_DATE, GENDER_TYPE)
                VALUES (?, 'legacy-hash', ?, '2099-01-01', 'test-key', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 1)
                """, seqUserId, encrypted("legacy@example.test"));
        jdbc.update("""
                INSERT INTO USER_RECOVERY_TOKEN
                (SEQ_USER_ID, TOKEN, TOKEN_CREATE_DATE, REG_DATE, UPDATE_DATE)
                VALUES (?, 'legacy-token', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """, seqUserId);
        Flyway.configure().dataSource(dataSource).load().migrate();
    }

    /**
     * テスト専用DBのプロセスを終了する。
     */
    @AfterAll
    static void stopMySql() {
        mysqlContainer.stop();
    }

    /**
     * 本人だけがリンクを利用でき、確定後には同じリンクと回復権限を再利用できないことを検証する。
     */
    @Test
    void bindsLinkToOneDashboardUserAndConsumesItOnlyOnce() {
        var jdbc = new JdbcTemplate(dataSource);
        try (var context = application()) {
            var queue = context.getBean(RecoveryMailQueueService.class);
            var recovery = context.getBean(DashboardUserRecoveryService.class);
            var dashboardUserRecoverySearchService = context.getBean(DashboardUserRecoverySearchService.class);
            String address = "single-use@example.test";
            long owner = createDashboardUser(jdbc, address, "original");
            long other = createDashboardUser(jdbc, "different@example.test", "unchanged");
            queue.requestMail(address, "single-use-source");
            var delivery = queue.prepareNext().orElseThrow();
            queue.finish(delivery, RecoveryDeliveryResult.ACCEPTED);

            assertThrows(RecoveryDeniedException.class, () -> recovery.openLink(other, delivery.token()));
            var grant = recovery.openLink(owner, delivery.token());
            var hash = recovery.preparePassword(grant, "NewPassword12-テスト用入力").passwordHash();
            recovery.resetPassword(grant, hash);

            assertThrows(RecoveryDeniedException.class, () -> recovery.openLink(owner, delivery.token()));
            assertThrows(RecoveryDeniedException.class, () -> recovery.checkGrant(grant));
            assertThrows(RecoveryDeniedException.class, () -> recovery.resetPassword(grant, hash));
            assertEquals(1L, consumed(jdbc, owner));
            assertNull(dashboardUserRecoverySearchService.findLoginVersion(owner, "original", address));
            assertNull(dashboardUserRecoverySearchService.findLoginVersion(owner, hash, "other@example.test"));
            assertEquals(1L, dashboardUserRecoverySearchService.findLoginVersion(owner, hash, address));
            assertEquals("unchanged", password(jdbc, other));
        }
    }

    /**
     * 旧ユーザの初期値と保存済みトークンが新方式の照合対象に入らないことを確認する。
     */
    @Test
    void migrationPreservesDashboardUsersAndExcludesLegacyTokens() {
        var jdbc = new JdbcTemplate(dataSource);
        Long seqUserId = jdbc.queryForObject("SELECT SEQ_USER_ID FROM DASHBOARD_USER_INFO WHERE MAIL_ADDRESS = ?",
                Long.class, encrypted("legacy@example.test"));
        try (var context = application()) {
            var dashboardUserRecoverySearchService = context.getBean(DashboardUserRecoverySearchService.class);
            assertEquals(0L, dashboardUserRecoverySearchService.findCurrentVersion(seqUserId));
            assertEquals("legacy-token",
                    jdbc.queryForObject("SELECT TOKEN FROM USER_RECOVERY_TOKEN WHERE SEQ_USER_ID = ?", String.class, seqUserId));
            assertNull(dashboardUserRecoverySearchService.findValidTokenByDigest(seqUserId, RecoverySecrets.digest("legacy-token")));
            assertEquals("legacy-hash", password(jdbc, seqUserId));
        }
    }

    /**
     * 同じリンク、または同じ一般利用者に発行した別リンクの競合で、更新成功が1回に限られることを確認する。
     *
     * @throws Exception
     *     競合の検証を実行できない場合
     */
    @Test
    void onlyOneConcurrentCompletionCanChangeThePassword() throws Exception {
        var jdbc = new JdbcTemplate(dataSource);
        try (var context = application()) {
            var queue = context.getBean(RecoveryMailQueueService.class);
            var recovery = context.getBean(DashboardUserRecoveryService.class);
            long sameUser = createDashboardUser(jdbc, "same-link@example.test", "before-hash");
            var oneGrant = grant(queue, recovery, "same-link@example.test", sameUser);
            assertSingleCommit(jdbc, recovery, oneGrant, oneGrant);
            assertEquals(1L, consumed(jdbc, sameUser));

            long separateUser = createDashboardUser(jdbc, "two-links@example.test", "before-hash");
            var first = grant(queue, recovery, "two-links@example.test", separateUser);
            var second = grant(queue, recovery, "two-links@example.test", separateUser);
            assertNotEquals(first.tokenId(), second.tokenId());
            assertSingleCommit(jdbc, recovery, first, second);
            assertEquals(1L, consumed(jdbc, separateUser));
            assertThrows(RecoveryDeniedException.class, () -> recovery.checkGrant(first));
            assertThrows(RecoveryDeniedException.class, () -> recovery.checkGrant(second));
        }
    }

    /**
     * トークン更新に失敗した場合に、先行したパスワード更新と回復バージョンがロールバックされる。
     */
    @Test
    void rollsBackWhenTheTokenCannotBeConsumed() {
        var jdbc = new JdbcTemplate(dataSource);
        try (var context = application()) {
            var queue = context.getBean(RecoveryMailQueueService.class);
            var recovery = context.getBean(DashboardUserRecoveryService.class);
            var dashboardUserRecoverySearchService = context.getBean(DashboardUserRecoverySearchService.class);
            long seqUserId = createDashboardUser(jdbc, "rollback@example.test", "before-hash");
            var grant = grant(queue, recovery, "rollback@example.test", seqUserId);

            var hash = recovery.preparePassword(grant, "NewPassword12-テスト用入力").passwordHash();
            jdbc.execute("ALTER TABLE USER_RECOVERY_TOKEN ADD CONSTRAINT test_recovery_unconsumed "
                    + "CHECK (CONSUMED_AT IS NULL OR SEQ_USER_ID <> " + seqUserId + ")");
            try {
                assertThrows(DataAccessException.class, () -> recovery.resetPassword(grant, hash));
            } finally {
                jdbc.execute("ALTER TABLE USER_RECOVERY_TOKEN DROP CHECK test_recovery_unconsumed");
            }
            assertEquals("before-hash", password(jdbc, seqUserId));
            assertEquals(0L, dashboardUserRecoverySearchService.findCurrentVersion(seqUserId));
            assertEquals(0L, consumed(jdbc, seqUserId));
            assertDoesNotThrow(() -> recovery.checkGrant(grant));
        }
    }

    /**
     * 期限到達と登録メール変更の後は、確認済みの回復状態からも更新できないことを確認する。
     */
    @Test
    void rejectsExpiredGrantsAndChangesToTheRegisteredAddress() {
        var jdbc = new JdbcTemplate(dataSource);
        try (var context = application()) {
            var queue = context.getBean(RecoveryMailQueueService.class);
            var recovery = context.getBean(DashboardUserRecoveryService.class);
            long seqUserId = createDashboardUser(jdbc, "bound@example.test", "before-hash");
            var expiring = grant(queue, recovery, "bound@example.test", seqUserId);
            var hash = recovery.preparePassword(expiring, "NewPassword12-テスト用入力").passwordHash();
            jdbc.update("UPDATE USER_RECOVERY_TOKEN SET EXPIRES_AT = UTC_TIMESTAMP(6) "
                    + "WHERE SEQ_USER_RECOVERY_TOKEN_ID = ?", expiring.tokenId());
            assertThrows(RecoveryDeniedException.class, () -> recovery.checkGrant(expiring));
            assertThrows(RecoveryDeniedException.class, () -> recovery.preparePassword(expiring, "NewPassword12-テスト用入力"));
            assertThrows(RecoveryDeniedException.class, () -> recovery.resetPassword(expiring, hash));

            var changed = grant(queue, recovery, "bound@example.test", seqUserId);
            jdbc.update("UPDATE DASHBOARD_USER_INFO SET MAIL_ADDRESS = ? WHERE SEQ_USER_ID = ?",
                    encrypted("new@example.test"), seqUserId);
            assertThrows(RecoveryDeniedException.class, () -> recovery.resetPassword(changed, hash));
            assertEquals("before-hash", password(jdbc, seqUserId));
            assertEquals(0L, consumed(jdbc, seqUserId));
        }
    }

    /**
     * 受付時は未登録も同じように保存し、送信時の判定と期限付き再試行をDBで確認する。
     */
    @Test
    void separatesMailAdmissionFromDeliveryAndHandlesUncertainOutcomes() {
        var jdbc = new JdbcTemplate(dataSource);
        try (var context = application()) {
            var queue = context.getBean(RecoveryMailQueueService.class);
            var recovery = context.getBean(DashboardUserRecoveryService.class);
            String address = "mail-retry@example.test";
            long seqUserId = createDashboardUser(jdbc, address, "before-hash");
            queue.requestMail("not-registered@example.test", "source-for-unknown");
            queue.requestMail(address, "source-for-known");

            assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM USER_RECOVERY_MAIL_REQUEST", Integer.class));
            assertTrue(queue.prepareNext().isEmpty());
            var first = queue.prepareNext().orElseThrow();
            assertEquals(address, first.address());
            assertEquals(1, first.attempts());
            assertNull(jdbc.queryForObject("SELECT TOKEN FROM USER_RECOVERY_TOKEN WHERE SEQ_USER_ID = ?",
                    String.class, seqUserId));
            assertDoesNotThrow(() -> recovery.openLink(seqUserId, first.token()));

            assertTrue(queue.prepareNext().isEmpty());
            queue.finish(first, RecoveryDeliveryResult.RETRYABLE_REJECTION);
            assertThrows(RecoveryDeniedException.class, () -> recovery.openLink(seqUserId, first.token()));
            assertTrue(queue.prepareNext().isEmpty());
            jdbc.update("UPDATE USER_RECOVERY_MAIL_REQUEST SET AVAILABLE_AT = UTC_TIMESTAMP(6) WHERE REQUEST_ID = ?",
                    first.requestId());

            var second = queue.prepareNext().orElseThrow();
            assertEquals(2, second.attempts());
            assertNotEquals(first.token(), second.token());
            queue.finish(second, RecoveryDeliveryResult.UNKNOWN);
            assertTrue(queue.prepareNext().isEmpty());
            assertDoesNotThrow(() -> recovery.openLink(seqUserId, second.token()));
        }
    }

    /**
     * 別々のタスクを模したリクエストで発行制限が共有されることを確認する。
     */
    @Test
    void countsRateLimitsBySourceAndAddressAcrossContexts() {
        var jdbc = new JdbcTemplate(dataSource);
        try (var first = application(); var second = application()) {
            var a = first.getBean(RecoveryMailQueueService.class);
            var b = second.getBean(RecoveryMailQueueService.class);
            String address = "limited@example.test";
            for (int attempt = 0; attempt < 3; attempt++) {
                a.requestMail(address, "first-request-source");
            }
            b.requestMail(address, "second-request-source");
            assertEquals(3, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM USER_RECOVERY_MAIL_REQUEST WHERE MAIL_ADDRESS = ?",
                    Integer.class, encrypted(address)));
            for (int attempt = 0; attempt < 4; attempt++) {
                assertTrue(a.allowLinkCheck("shared-link-source"));
            }
            assertFalse(b.allowLinkCheck("shared-link-source"));

            assertTrue(a.prepareNext().isEmpty());
            assertTrue(a.prepareNext().isEmpty());
            assertTrue(b.prepareNext().isEmpty());
        }
    }

    /**
     * 本番と同じトランザクション、MyBatis、キャッシュの構成を使うテストコンテキストを作る。
     *
     * @return 外部サービスから隔離した回復処理のコンテキスト
     */
    private AnnotationConfigApplicationContext application() {
        var context = new AnnotationConfigApplicationContext();
        var crypter = mock(AesCrypter.class);
        when(crypter.encrypt(anyString())).thenAnswer(invocation -> encrypted(invocation.getArgument(0)));
        when(crypter.decrypt(anyString())).thenAnswer(invocation -> ((String) invocation.getArgument(0)).substring(4));
        context.getBeanFactory().registerSingleton("aesCrypter", crypter);
        context.getBeanFactory().registerSingleton("entityCrypter", mock(EntityCrypter.class));
        context.register(PasswordConfig.class);
        context.registerBean(DataSource.class, () -> dataSource);
        context.registerBean(PlatformTransactionManager.class, () -> new JdbcTransactionManager(dataSource));
        context.registerBean(RecoverySettings.class, () -> new RecoverySettings(60, 8, 3, 4, 120, 30, 2));
        context.register(DbConfig.class, MybatisAutoConfiguration.class, TransactionAutoConfiguration.class,
                CacheAutoConfiguration.class,
                DashboardUserRecoveryServiceImpl.class, RecoveryMailQueueServiceImpl.class,
                DashboardUserRecoveryCreateServiceImpl.class, DashboardUserRecoverySearchServiceImpl.class,
                DashboardUserRecoveryUpdateServiceImpl.class, DashboardUserRecoveryDeleteServiceImpl.class);
        context.refresh();
        return context;
    }

    /**
     * スキーマに必要な項目を埋めた利用者を作成する。
     *
     * @param jdbc
     *     テスト専用DBの操作
     * @param address
     *     テストの登録アドレス
     * @param hash
     *     パスワードのテスト保存値
     * @return 登録したユーザID
     */
    private static long createDashboardUser(JdbcTemplate jdbc, String address, String hash) {
        jdbc.update("""
                INSERT INTO DASHBOARD_USER_INFO
                (PASSWORD, MAIL_ADDRESS, PASSWORD_EXPIRE, REG_DATE, UPDATE_DATE, GENDER_TYPE)
                VALUES (?, ?, '2099-01-01', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 1)
                """, hash, encrypted(address));
        return jdbc.queryForObject("SELECT SEQ_USER_ID FROM DASHBOARD_USER_INFO WHERE MAIL_ADDRESS = ?",
                Long.class, encrypted(address));
    }

    /**
     * 暗号文と平文を区別できるようにテスト用の表現へ変換する。
     *
     * @param address
     *     テストの入力アドレス
     * @return DBフィクスチャとモックで共通に使用する値
     */
    private static String encrypted(String address) {
        return "enc:" + address;
    }

    /**
     * 受付からDBでの発行を通り、メールリンクと同じ照合で回復権限を作成する。
     *
     * @param queue
     *     送信依頼のキュー
     * @param recovery
     *     リンクを照合するサービス
     * @param address
     *     テスト利用者の登録アドレス
     * @param seqUserId
     *     対象ユーザID
     * @return 発行済みの回復権限
     */
    private RecoveryGrant grant(RecoveryMailQueueService queue,
            DashboardUserRecoveryService recovery, String address, long seqUserId) {
        queue.requestMail(address, address);
        Delivery delivery = queue.prepareNext().orElseThrow();
        assertEquals(seqUserId, delivery.userId());
        queue.finish(delivery, RecoveryDeliveryResult.ACCEPTED);
        return recovery.openLink(seqUserId, delivery.token());
    }

    /**
     * 2つの更新を同時に開始し、DBで確定した状態が片方だけであることを確認する。
     *
     * @param jdbc
     *     テスト専用DBの操作
     * @param recovery
     *     トランザクションを使う回復サービス
     * @param first
     *     一方の回復権限
     * @param second
     *     競合するもう一方の回復権限
     * @throws Exception
     *     並行処理が時間内に終了しなかった場合
     */
    private void assertSingleCommit(JdbcTemplate jdbc, DashboardUserRecoveryService recovery,
            RecoveryGrant first, RecoveryGrant second) throws Exception {
        var gate = new CountDownLatch(1);
        try (var threads = Executors.newVirtualThreadPerTaskExecutor()) {
            var hashA = recovery.preparePassword(first, "WorkerA12-テスト用入力").passwordHash();
            var hashB = recovery.preparePassword(second, "WorkerB12-テスト用入力").passwordHash();
            var resultA = threads.submit(completion(recovery, first, hashA, gate));
            var resultB = threads.submit(completion(recovery, second, hashB, gate));
            gate.countDown();
            List<Boolean> results = List.of(resultA.get(15, TimeUnit.SECONDS), resultB.get(15, TimeUnit.SECONDS));
            assertEquals(1, results.stream().filter(Boolean::booleanValue).count());
            String stored = password(jdbc, first.userId());
            assertTrue((results.getFirst() ? hashA : hashB).equals(stored));
            assertTrue(new PasswordConfig().passwordEncoder()
                    .matches(results.getFirst() ? "WorkerA12-テスト用入力" : "WorkerB12-テスト用入力", stored));
        }
    }

    /**
     * 競合テストの開始合図を待って更新処理を呼ぶ。
     *
     * @param recovery
     *     トランザクションを使う回復サービス
     * @param grant
     *     更新を要求する回復権限
     * @param hash
     *     この処理の保存値
     * @param gate
     *     並行処理の開始合図
     * @return 確定した場合だけtrueを返す処理
     */
    private Callable<Boolean> completion(DashboardUserRecoveryService recovery, RecoveryGrant grant,
            String hash, CountDownLatch gate) {
        return () -> {
            gate.await();
            try {
                recovery.resetPassword(grant, hash);
                return true;
            } catch (RecoveryDeniedException e) {
                return false;
            }
        };
    }

    /**
     * 確定済みのパスワード保存値を取得する。
     *
     * @param jdbc
     *     テスト専用DBの操作
     * @param seqUserId
     *     対象ユーザID
     * @return 保存済みのテスト用ハッシュ
     */
    private String password(JdbcTemplate jdbc, long seqUserId) {
        return jdbc.queryForObject("SELECT PASSWORD FROM DASHBOARD_USER_INFO WHERE SEQ_USER_ID = ?",
                String.class, seqUserId);
    }

    /**
     * 対象用のトークンが何件消費されたか確認する。
     *
     * @param jdbc
     *     テスト専用DBの操作
     * @param seqUserId
     *     対象ユーザID
     * @return 消費済みトークン数
     */
    private long consumed(JdbcTemplate jdbc, long seqUserId) {
        return jdbc.queryForObject("""
                SELECT COUNT(*) FROM USER_RECOVERY_TOKEN WHERE SEQ_USER_ID = ? AND CONSUMED_AT IS NOT NULL
                """, Long.class, seqUserId);
    }
}
