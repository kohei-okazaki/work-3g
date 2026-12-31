package jp.co.ha.business.component;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mybatis.spring.boot.autoconfigure.MybatisAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.cache.autoconfigure.CacheAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.transaction.autoconfigure.TransactionAutoConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import jp.co.ha.business.aihealth.service.AiHealthRecoveryService;
import jp.co.ha.business.aihealth.service.AiHealthRetention;
import jp.co.ha.business.aihealth.service.AiHealthRetentionService;
import jp.co.ha.business.aihealth.service.AiHealthSettlementService;
import jp.co.ha.business.config.PasswordConfig;
import jp.co.ha.business.db.crud.AiHealthInvalidationService;
import jp.co.ha.business.db.crud.AiHealthLedgerService;
import jp.co.ha.business.db.crud.HealthInfoFileSettingWriteService;
import jp.co.ha.business.db.crud.DashboardUserInfoSearchService;
import jp.co.ha.business.db.crud.DashboardUserInfoWriteService;
import jp.co.ha.business.db.crud.HealthInfoFileSettingSearchService;
import jp.co.ha.business.db.crud.HealthInfoSearchService;
import jp.co.ha.business.db.crud.UserHealthGoalSelectService;
import jp.co.ha.business.db.crud.UserHealthGoalWriteService;
import jp.co.ha.business.exception.BusinessErrorCode;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.user.dto.DashboardUserDto;
import jp.co.ha.business.user.dto.DashboardUserPassword;
import jp.co.ha.business.user.service.DashboardUserService;
import jp.co.ha.common.crypt.Crypter;
import jp.co.ha.common.db.EntityCrypterImpl;
import jp.co.ha.db.config.DbConfig;
import jp.co.ha.db.entity.HealthInfoFileSetting;

/**
 * 自動構成されたトランザクションマネージャーを使い、MyBatisとDB共通AOPを通る書き込みを検証する。
 *
 * @version 1.0.0
 */
public class DashboardUserTransactionTest {

    /**
     * ユーザ登録で採番されたユーザIDを共有する3行が、同じトランザクションで確定することを確認する。
     */
    @Test
    void commitsUserAndBothRelatedRows() {
        withDatabase((context, jdbc) -> {
            assertDoesNotThrow(
                    () -> context.getBean(DashboardUserService.class).register(user()));

            assertEquals(1,
                    jdbc.queryForObject(
                            """
                                    SELECT COUNT(*) FROM DASHBOARD_USER_INFO U
                                    JOIN HEALTH_INFO_FILE_SETTING F ON F.SEQ_USER_ID = U.SEQ_USER_ID
                                    JOIN USER_HEALTH_GOAL G ON G.SEQ_USER_ID = U.SEQ_USER_ID
                                    WHERE U.MAIL_ADDRESS = ? AND F.HEADER_FLAG = FALSE AND G.WEIGHT = 62.500
                                    """,
                            Integer.class, "registration@example.test"));
        });
    }

    /**
     * 関連テーブルの制約違反で、それまでに書き込んだ行も取り消されることを確認する。
     *
     * @param failingTable
     *     2件目または3件目のINSERTを拒否するテーブル
     */
    @ParameterizedTest
    @ValueSource(strings = { "HEALTH_INFO_FILE_SETTING", "USER_HEALTH_GOAL" })
    void rollsBackEarlierInsertsWhenRelatedInsertFails(String failingTable) {
        withDatabase((context, jdbc) -> {
            jdbc.execute("ALTER TABLE " + failingTable
                    + " ADD CONSTRAINT REJECT_REGISTRATION CHECK (SEQ_USER_ID < 0)");

            var error = assertThrows(BusinessException.class,
                    () -> context.getBean(DashboardUserService.class).register(user()));

            assertEquals(BusinessErrorCode.USER_REGIST_ERROR, error.getErrorCode());
            assertCheckConstraintViolation(error);
            assertEquals(0,
                    jdbc.queryForObject("SELECT COUNT(*) FROM DASHBOARD_USER_INFO", Integer.class));
            assertEquals(0, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM HEALTH_INFO_FILE_SETTING", Integer.class));
            assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM USER_HEALTH_GOAL",
                    Integer.class));
        });
    }

    /**
     * 目標の再登録が失敗したときはユーザとファイル設定も更新前に戻り、再試行で更新が確定することを確認する。
     */
    @Test
    void rollsBackUserUpdateAndCommitsRetry() {
        withDatabase((context, jdbc) -> {
            var component = context.getBean(DashboardUserService.class);
            var registration = user();
            var encoder = context.getBean(PasswordEncoder.class);
            assertDoesNotThrow(() -> component.register(registration));
            String stored = jdbc.queryForObject("SELECT PASSWORD FROM DASHBOARD_USER_INFO",
                    String.class);
            assertTrue(stored.startsWith("{pbkdf2-sha256}"));
            assertTrue(encoder.matches("Registration-fixture", stored));
            long seqUserId = jdbc.queryForObject("SELECT SEQ_USER_ID FROM DASHBOARD_USER_INFO", Long.class);
            jdbc.execute(
                    "ALTER TABLE USER_HEALTH_GOAL ADD CONSTRAINT WEIGHT_LIMIT CHECK (WEIGHT <= 70)");
            var update = user();
            update.setSeqUserId(seqUserId);
            assertTrue(component.preparePasswordChange(seqUserId, "wrong", "Updated-fixture").isEmpty());
            update.setPassword(component.preparePasswordChange(seqUserId, "Registration-fixture", "Updated-fixture")
                    .orElseThrow());
            var original = jdbc.queryForMap(
                    "SELECT PASSWORD_EXPIRE FROM DASHBOARD_USER_INFO WHERE SEQ_USER_ID = ?",
                    seqUserId);
            assertThrows(NoSuchMethodException.class, () -> update.getClass().getMethod("setApiKey", String.class));
            update.setPasswordExpire(LocalDate.of(2099, 1, 1));
            update.setRemarks("updated");
            update.setHeaderFlag(true);
            update.setGoalWeight(new BigDecimal("75.000"));

            var error = assertThrows(BusinessException.class,
                    () -> component.updateSettings(update));
            assertEquals(BusinessErrorCode.USER_UPDATE_ERROR, error.getErrorCode());
            assertCheckConstraintViolation(error);
            String versionSql = "SELECT RECOVERY_VERSION FROM DASHBOARD_USER_INFO WHERE SEQ_USER_ID = ?";
            assertEquals(0L, jdbc.queryForObject(versionSql, Long.class, seqUserId));
            assertTrue(stored.equals(
                    jdbc.queryForObject("SELECT PASSWORD FROM DASHBOARD_USER_INFO", String.class)));
            assertNull(jdbc.queryForObject(
                    "SELECT REMARKS FROM DASHBOARD_USER_INFO WHERE SEQ_USER_ID = ?", String.class, seqUserId));
            assertEquals(Boolean.FALSE, jdbc.queryForObject(
                    "SELECT HEADER_FLAG FROM HEALTH_INFO_FILE_SETTING WHERE SEQ_USER_ID = ?",
                    Boolean.class, seqUserId));
            assertEquals(new BigDecimal("62.500"), activeGoalWeight(jdbc, seqUserId));

            jdbc.update("""
                    INSERT INTO HEALTH_INFO (SEQ_USER_ID, HEIGHT, WEIGHT, BMI, STANDARD_WEIGHT,
                      HEALTH_INFO_REG_DATE, SEQ_BMI_RANGE_MT_ID, DELETE_FLAG, REG_DATE, UPDATE_DATE)
                    VALUES (?, 170, 61, 21, 64, NOW(), 1, FALSE, NOW(), NOW()),
                           (?, 170, 62, 21, 64, NOW(), 1, FALSE, NOW(), NOW()),
                           (?, 170, 63, 21, 64, NOW(), 1, TRUE, NOW(), NOW()),
                           (?, 170, 64, 21, 64, NOW(), 1, FALSE, NOW(), NOW())
                    """, seqUserId, seqUserId, seqUserId, seqUserId + 1);
            jdbc.update("UPDATE HEALTH_INFO SET BODY_FAT_PERCENTAGE = 21 WHERE SEQ_USER_ID = ?", seqUserId);
            update.setGoalBodyFatPercentage(new BigDecimal("18"));
            update.setGoalWeight(new BigDecimal("65.000"));
            assertDoesNotThrow(() -> component.updateSettings(update));
            assertEquals(1L, jdbc.queryForObject(versionSql, Long.class, seqUserId));
            String changed = jdbc.queryForObject("SELECT PASSWORD FROM DASHBOARD_USER_INFO",
                    String.class);
            assertTrue(encoder.matches("Updated-fixture", changed));
            assertFalse(encoder.matches("Registration-fixture", changed));
            assertTrue(original.equals(jdbc.queryForMap(
                    "SELECT PASSWORD_EXPIRE FROM DASHBOARD_USER_INFO WHERE SEQ_USER_ID = ?",
                    seqUserId)));
            assertEquals("updated",
                    jdbc.queryForObject("SELECT REMARKS FROM DASHBOARD_USER_INFO WHERE SEQ_USER_ID = ?",
                            String.class, seqUserId));
            assertEquals(Boolean.TRUE, jdbc.queryForObject(
                    "SELECT HEADER_FLAG FROM HEALTH_INFO_FILE_SETTING WHERE SEQ_USER_ID = ?",
                    Boolean.class, seqUserId));
            assertEquals(new BigDecimal("65.000"), activeGoalWeight(jdbc, seqUserId));
            String baseline = "SELECT BASELINE_WEIGHT FROM USER_HEALTH_GOAL WHERE DELETE_FLAG = FALSE";
            assertEquals(new BigDecimal("62.000"), jdbc.queryForObject(baseline, BigDecimal.class));
            jdbc.update("UPDATE HEALTH_INFO SET WEIGHT = 64 WHERE SEQ_USER_ID = ?", seqUserId);
            update.setPassword(component.preparePasswordChange(seqUserId, "Updated-fixture", "Next-update-fixture")
                    .orElseThrow());
            update.setGoalWeight(new BigDecimal("65"));
            assertDoesNotThrow(() -> component.updateSettings(update));
            assertEquals(new BigDecimal("62.000"), jdbc.queryForObject(baseline, BigDecimal.class));
            assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM USER_HEALTH_GOAL", Integer.class));
            jdbc.update("UPDATE HEALTH_INFO SET BODY_FAT_PERCENTAGE = 20, MUSCLE_MASS = 30 WHERE SEQ_USER_ID = ?", seqUserId);
            update.setGoalMuscleMass(new BigDecimal("32"));
            update.setPassword(component.preparePasswordChange(seqUserId, "Next-update-fixture", "Third-update-fixture")
                    .orElseThrow());
            assertDoesNotThrow(() -> component.updateSettings(update));
            assertEquals(new BigDecimal("62.000"), jdbc.queryForObject(baseline, BigDecimal.class));
            assertEquals(new BigDecimal("21.000"), jdbc.queryForObject(
                    baseline.replace("BASELINE_WEIGHT", "BASELINE_BODY_FAT_PERCENTAGE"), BigDecimal.class));
            assertEquals(new BigDecimal("30.000"), jdbc.queryForObject(
                    baseline.replace("BASELINE_WEIGHT", "BASELINE_MUSCLE_MASS"), BigDecimal.class));
        });
    }

    /**
     * 自動構成の既定分離レベルと異なる接続でも、新規のユーザ書き込みはREAD_COMMITTEDで実行される。
     */
    @Test
    void startsReadCommittedTransaction() {
        withDatabase((context, jdbc) -> {
            ConnectionCallback<Integer> isolation = Connection::getTransactionIsolation;
            assertEquals(Connection.TRANSACTION_REPEATABLE_READ, jdbc.execute(isolation));
            var transaction = context.getBean(UserWriteTransaction.class);

            Integer transactionIsolation = transaction.execute(() -> {
                assertFalse(
                        TransactionSynchronizationManager.isCurrentTransactionReadOnly());
                return jdbc.execute(isolation);
            });
            assertEquals(Connection.TRANSACTION_READ_COMMITTED, transactionIsolation);
            assertEquals(Connection.TRANSACTION_REPEATABLE_READ, jdbc.execute(isolation));
        });
    }

    /**
     * ユーザ登録が既存トランザクションに参加し、外側のロールバックで関連レコードも取り消されることを確認する。
     */
    @Test
    void joinsExistingTransaction() {
        withDatabase((context, jdbc) -> {
            var transaction = context.getBean(TransactionTemplate.class);
            var component = context.getBean(DashboardUserService.class);
            transaction.executeWithoutResult(status -> {
                assertDoesNotThrow(() -> component.register(user()));
                assertEquals(1,
                        jdbc.queryForObject("SELECT COUNT(*) FROM DASHBOARD_USER_INFO", Integer.class));
                status.setRollbackOnly();
            });

            assertEquals(0,
                    jdbc.queryForObject("SELECT COUNT(*) FROM DASHBOARD_USER_INFO", Integer.class));
            assertEquals(0, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM HEALTH_INFO_FILE_SETTING", Integer.class));
            assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM USER_HEALTH_GOAL",
                    Integer.class));
        });
    }

    /**
     * 宣言的に開始したトランザクションの正常終了と、書き込み後の例外によるロールバックを確認する。
     */
    @Test
    void commitsAndRollsBackAnnotatedTransactions() {
        withDatabase((context, jdbc) -> {
            var writer = context.getBean(TransactionalWriter.class);

            writer.write(1L, false);
            assertThrows(IllegalStateException.class, () -> writer.write(2L, true));

            assertEquals(List.of(1L), jdbc.queryForList(
                    "SELECT SEQ_USER_ID FROM HEALTH_INFO_FILE_SETTING", Long.class));
        });
    }

    /**
     * H2とMySQLの両方で、業務処理に必要なトランザクションとキャッシュの構成を揃える。
     *
     * @return 各テストで接続先を指定するためのコンテキストランナー
     */
    static ApplicationContextRunner userTransactionRunner() {
        return userTransactionRunner(Clock.system(ZoneId.of("Asia/Tokyo")));
    }

    /**
     * 本人更新と分析の取引に共通の判定時刻を設定する。
     *
     * @param clock
     *     試験用の時計
     * @return 専用DB用のコンテキスト
     */
    static ApplicationContextRunner userTransactionRunner(Clock clock) {
        var crypter = mock(Crypter.class);
        when(crypter.encrypt(anyString()))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(crypter.decrypt(anyString()))
                .thenAnswer(invocation -> invocation.getArgument(0));
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        DataSourceAutoConfiguration.class,
                        DataSourceTransactionManagerAutoConfiguration.class,
                        TransactionAutoConfiguration.class,
                        MybatisAutoConfiguration.class, CacheAutoConfiguration.class))
                .withUserConfiguration(UserTransactionConfiguration.class)
                .withBean(Clock.class, () -> clock)
                .withBean(AiHealthRetention.class, () -> new AiHealthRetention(90, 30, 90, 13))
                .withBean(AiHealthLedgerService.class).withBean(AiHealthInvalidationService.class)
                .withBean(AiHealthSettlementService.class).withBean(AiHealthRecoveryService.class)
                .withBean(AiHealthRetentionService.class)
                .withBean("aesCrypter", Crypter.class, () -> crypter);
    }

    /**
     * 一時DBに対象テーブルを用意し、本番と同じキャッシュ構成でトランザクションを検証する。
     *
     * @param assertions
     *     DB初期化後に行う操作と検証
     */
    private void withDatabase(
            BiConsumer<AssertableApplicationContext, JdbcTemplate> assertions) {
        userTransactionRunner()
                .withPropertyValues(
                        "spring.datasource.url=jdbc:h2:mem:" + UUID.randomUUID()
                                + ";MODE=MySQL",
                        "spring.datasource.hikari.transaction-isolation=TRANSACTION_REPEATABLE_READ")
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    var dataSource = context.getBean(DataSource.class);
                    new ResourceDatabasePopulator(
                            new ClassPathResource("user-transaction-schema.sql"))
                                    .execute(dataSource);
                    assertions.accept(context, new JdbcTemplate(dataSource));
                });
    }

    /**
     * 想定したDBのチェック制約によって書き込みが失敗したことを確認する。
     *
     * @param error
     *     業務処理から返された例外
     */
    private void assertCheckConstraintViolation(BusinessException error) {
        var violation = assertInstanceOf(DataIntegrityViolationException.class,
                error.getCause());
        var sql = assertInstanceOf(SQLException.class, violation.getMostSpecificCause());
        assertEquals("23513", sql.getSQLState());
    }

    /**
     * ユーザに対して現在有効な目標体重を取得する。
     *
     * @param jdbc
     *     トランザクションの完了後に照会するJDBCテンプレート
     * @param seqUserId
     *     対象のユーザID
     * @return 有効な目標体重
     */
    private BigDecimal activeGoalWeight(JdbcTemplate jdbc, long seqUserId) {
        return jdbc.queryForObject(
                """
                        SELECT WEIGHT FROM USER_HEALTH_GOAL WHERE SEQ_USER_ID = ? AND DELETE_FLAG = FALSE
                        """,
                BigDecimal.class, seqUserId);
    }

    /**
     * テスト用のユーザ入力を用意する。
     *
     * @return 登録と更新に必要な値を含むDTO
     */
    private DashboardUserDto user() {
        var dto = new DashboardUserDto();
        dto.setMailAddress("registration@example.test");
        dto.setPassword(DashboardUserPassword.registration("Registration-fixture", new PasswordConfig().passwordEncoder()));
        dto.setBirthDate(LocalDate.of(1990, 1, 1));
        dto.setGenderType("1");
        dto.setDeleteFlag(false);
        dto.setHeaderFlag(false);
        dto.setFooterFlag(false);
        dto.setMaskFlag(false);
        dto.setEnclosureCharFlag(false);
        dto.setGoalWeight(new BigDecimal("62.500"));
        return dto;
    }

    /**
     * ユーザ登録・更新に参加するサービス、MyBatis、AOPを登録する。
     *
     * @version 1.0.0
     */
    @Configuration(proxyBeanMethods = false)
    @EnableAspectJAutoProxy(proxyTargetClass = true)
    @Import({ DbConfig.class, PasswordConfig.class, DashboardUserService.class,
            UserWriteTransaction.class,
            DashboardUserInfoWriteService.class,
            DashboardUserInfoSearchService.class, HealthInfoFileSettingWriteService.class,
            HealthInfoFileSettingSearchService.class, HealthInfoSearchService.class,
            UserHealthGoalWriteService.class, UserHealthGoalSelectService.class,
            EntityCrypterImpl.class,
            TransactionalWriter.class })
    public static class UserTransactionConfiguration {
    }

    /**
     * ファイル設定の書き込み後に成否を切り替え、宣言的トランザクションの境界を検証する。
     *
     * @version 1.0.0
     */
    public static class TransactionalWriter {

        /** MyBatis経由でファイル設定を登録する業務サービス。 */
        private final HealthInfoFileSettingWriteService healthInfoFileSettingWriteService;

        /**
         * テスト対象の書き込みサービスを受け取る。
         *
         * @param healthInfoFileSettingWriteService
         *     ファイル設定を保存するサービス
         */
        public TransactionalWriter(HealthInfoFileSettingWriteService healthInfoFileSettingWriteService) {
            this.healthInfoFileSettingWriteService = healthInfoFileSettingWriteService;
        }

        /**
         * ファイル設定を書き込み、失敗ケースでは登録後に例外を送出する。
         *
         * @param seqUserId
         *     書き込む設定のユーザID
         * @param fail
         *     登録後に例外を送出するかどうか
         * @throws IllegalStateException
         *     失敗ケースでロールバックさせる場合
         */
        @Transactional
        public void write(long seqUserId, boolean fail) {
            var setting = new HealthInfoFileSetting();
            setting.setSeqUserId(seqUserId);
            setting.setHeaderFlag(false);
            setting.setFooterFlag(false);
            setting.setMaskFlag(false);
            setting.setEnclosureCharFlag(false);
            healthInfoFileSettingWriteService.create(setting);
            if (fail) {
                throw new IllegalStateException("rollback requested after insert");
            }
        }
    }
}
