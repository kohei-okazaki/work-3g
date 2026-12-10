package jp.co.ha.business.component;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.mybatis.spring.boot.autoconfigure.MybatisAutoConfiguration;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.configuration.support.MapJobRegistry;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.support.JobOperatorFactoryBean;
import org.springframework.batch.core.repository.support.JdbcJobRepositoryFactoryBean;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.mysql.MySQLContainer;

import jp.co.ha.business.component.UserTransactionTest.UserTransactionConfiguration;
import jp.co.ha.business.dto.UserDto;
import jp.co.ha.business.exception.BusinessErrorCode;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.common.crypt.Crypter;

/**
 * 本番のFlywayマイグレーションを適用したMySQLで、業務書き込みとバッチ実行履歴を検証する。
 *
 * @version 1.0.0
 */
@Tag("integration")
@EnabledIfSystemProperty(named = "ha.mysql.integration", matches = "true")
public class MySqlPersistenceIntegrationTest {

    /** ローカル開発環境と同じMySQLのバージョンを使うテスト専用コンテナ。 */
    private static final MySQLContainer MYSQL = new MySQLContainer("mysql:9.7.4")
            .withDatabaseName("work3g_integration");

    /** 移行後のコミット結果とバッチ実行履歴を参照するための接続。 */
    private static DriverManagerDataSource dataSource;

    /**
     * 新しいスキーマに旧バージョンを適用し、既存の採番値が移行されることを確認する。
     */
    @BeforeAll
    static void migrateSchema() {
        MYSQL.start();
        dataSource = new DriverManagerDataSource(MYSQL.getJdbcUrl(), MYSQL.getUsername(),
                MYSQL.getPassword());
        var jdbc = new JdbcTemplate(dataSource);
        var previous = Flyway.configure().dataSource(dataSource)
                .target(MigrationVersion.fromVersion("1.0.2")).load();
        assertEquals(3, previous.migrate().migrationsExecuted);
        assertEquals(1, jdbc.update("UPDATE BATCH_JOB_SEQ SET ID = 73"));

        var latest = Flyway.configure().dataSource(dataSource).load();
        assertTrue(latest.migrate().migrationsExecuted >= 1);
        assertEquals(73L, jdbc.queryForObject("SELECT ID FROM BATCH_JOB_INSTANCE_SEQ", Long.class));
    }

    /**
     * テスト専用のMySQLを終了してテストデータを破棄する。
     */
    @AfterAll
    static void stopMySql() {
        MYSQL.stop();
    }

    /**
     * マイグレーションの履歴と旧テーブル名の廃止をMySQLで確認する。
     */
    @Test
    void upgradesBatchSequenceAndValidatesMigrationHistory() {
        var flyway = Flyway.configure().dataSource(dataSource).load();
        flyway.validate();
        assertTrue(Arrays.stream(flyway.info().applied())
                .anyMatch(migration -> MigrationVersion.fromVersion("1.0.3").equals(migration.getVersion())));
        assertEquals(0, flyway.migrate().migrationsExecuted);
        assertEquals(0, new JdbcTemplate(dataSource).queryForObject("""
                SELECT COUNT(*) FROM information_schema.tables
                WHERE table_schema = DATABASE() AND table_name = 'BATCH_JOB_SEQ'
                """, Integer.class));
    }

    /**
     * 実サービスで登録した利用者がMyBatisのAPI利用条件を満たし、期限切れと削除済みの場合は除外されることを確認する。
     */
    @Test
    void activeUserMapperExcludesExpiredAndDeletedRows() {
        withUserComponent(component -> {
            var jdbc = new JdbcTemplate(dataSource);
            var user = user("eligibility@example.test", "62.500");
            assertDoesNotThrow(() -> component.executeRegistUser(user));
            var id = jdbc.queryForObject("SELECT SEQ_USER_ID FROM USER WHERE MAIL_ADDRESS = ?",
                    Long.class, user.getMailAddress());

            assertEquals(user.getMailAddress(), component.findApiUsableById(id).orElseThrow().getMailAddress());
            assertEquals(1, jdbc.update("""
                    UPDATE USER SET PASSWORD_EXPIRE = CURRENT_DATE - INTERVAL 1 DAY
                    WHERE SEQ_USER_ID = ?
                    """, id));
            assertTrue(component.findApiUsableById(id).isEmpty());
            assertEquals(1, jdbc.update("""
                    UPDATE USER SET PASSWORD_EXPIRE = CURRENT_DATE + INTERVAL 1 DAY, DELETE_FLAG = TRUE
                    WHERE SEQ_USER_ID = ?
                    """, id));
            assertTrue(component.findApiUsableById(id).isEmpty());
        });
    }

    /**
     * 3件目の書き込みでMySQLの制約違反を発生させ、先行INSERTの取消しと再試行時の確定を確認する。
     */
    @Test
    void rollsBackEarlierInsertsAndCommitsTheRetry() {
        withUserComponent(component -> {
            var jdbc = new JdbcTemplate(dataSource);
            jdbc.execute("ALTER TABLE USER_HEALTH_GOAL ADD CONSTRAINT TEST_WEIGHT_LIMIT CHECK (WEIGHT <= 70)");
            try {
                int usersBefore = jdbc.queryForObject("SELECT COUNT(*) FROM USER", Integer.class);
                int settingsBefore = jdbc.queryForObject("SELECT COUNT(*) FROM HEALTH_INFO_FILE_SETTING",
                        Integer.class);
                int goalsBefore = jdbc.queryForObject("SELECT COUNT(*) FROM USER_HEALTH_GOAL", Integer.class);
                var user = user("rollback@example.test", "75.000");

                var failure = assertThrows(BusinessException.class, () -> component.executeRegistUser(user));
                assertEquals(BusinessErrorCode.USER_REGIST_ERROR, failure.getErrorCode());
                var violation = assertInstanceOf(DataAccessException.class, failure.getCause());
                var sql = assertInstanceOf(SQLException.class, violation.getMostSpecificCause());
                assertEquals(3819, sql.getErrorCode());
                assertEquals(usersBefore, jdbc.queryForObject("SELECT COUNT(*) FROM USER", Integer.class));
                assertEquals(settingsBefore, jdbc.queryForObject(
                        "SELECT COUNT(*) FROM HEALTH_INFO_FILE_SETTING", Integer.class));
                assertEquals(goalsBefore, jdbc.queryForObject("SELECT COUNT(*) FROM USER_HEALTH_GOAL", Integer.class));

                user.setGoalWeight(new BigDecimal("65.000"));
                assertDoesNotThrow(() -> component.executeRegistUser(user));
                assertEquals(1, jdbc.queryForObject("""
                        SELECT COUNT(*) FROM USER U
                        JOIN HEALTH_INFO_FILE_SETTING F ON F.SEQ_USER_ID = U.SEQ_USER_ID
                        JOIN USER_HEALTH_GOAL G ON G.SEQ_USER_ID = U.SEQ_USER_ID
                        WHERE U.MAIL_ADDRESS = ? AND F.HEADER_FLAG = FALSE AND G.WEIGHT = 65.000
                        """, Integer.class, user.getMailAddress()));
            } finally {
                jdbc.execute("ALTER TABLE USER_HEALTH_GOAL DROP CHECK TEST_WEIGHT_LIMIT");
            }
        });
    }

    /**
     * 実際のMySQLジョブリポジトリに異常終了を保存し、同一インスタンスの再実行結果を照合する。
     *
     * @throws Exception
     *     ジョブリポジトリの初期化、起動または再実行に失敗した場合
     */
    @Test
    void restartsFailedJobWithPersistedMySqlExecution() throws Exception {
        var transactionManager = new DataSourceTransactionManager(dataSource);
        var factory = new JdbcJobRepositoryFactoryBean();
        factory.setDataSource(dataSource);
        factory.setTransactionManager(transactionManager);
        factory.afterPropertiesSet();
        var repository = factory.getObject();
        var attempts = new AtomicInteger();
        var step = new StepBuilder("integration-step", repository)
                .tasklet((contribution, context) -> {
                    if (attempts.incrementAndGet() == 1) {
                        throw new IllegalStateException("first attempt fails");
                    }
                    return RepeatStatus.FINISHED;
                }, transactionManager).build();
        var job = new JobBuilder("mysql-integration-restart", repository).start(step).build();
        var registry = new MapJobRegistry();
        registry.register(job);
        var operatorFactory = new JobOperatorFactoryBean();
        operatorFactory.setJobRepository(repository);
        operatorFactory.setJobRegistry(registry);
        operatorFactory.setTaskExecutor(new SyncTaskExecutor());
        operatorFactory.afterPropertiesSet();
        var operator = operatorFactory.getObject();
        var parameters = new JobParametersBuilder().addString("run.id", "phase-2").toJobParameters();
        var first = operator.start(job, parameters);
        assertEquals(BatchStatus.FAILED, first.getStatus());

        var stored = repository.getJobExecution(first.getId());
        assertEquals(BatchStatus.FAILED, stored.getStatus());
        var retry = operator.restart(stored);

        assertEquals(BatchStatus.COMPLETED, retry.getStatus());
        assertNotEquals(first.getId(), retry.getId());
        assertEquals(first.getJobInstance(), retry.getJobInstance());
        assertEquals(2, attempts.get());
        var jdbc = new JdbcTemplate(dataSource);
        assertEquals("FAILED", jdbc.queryForObject(
                "SELECT STATUS FROM BATCH_JOB_EXECUTION WHERE JOB_EXECUTION_ID = ?", String.class, first.getId()));
        assertEquals("COMPLETED", jdbc.queryForObject(
                "SELECT STATUS FROM BATCH_JOB_EXECUTION WHERE JOB_EXECUTION_ID = ?", String.class, retry.getId()));
    }

    /**
     * 既存の業務トランザクション用コンテキストを本番のDDLを適用したMySQLに接続する。
     *
     * @param assertions
     *     業務サービスを使った操作とアサーション
     */
    private void withUserComponent(Consumer<UserComponent> assertions) {
        var crypter = mock(Crypter.class);
        when(crypter.encrypt(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
        when(crypter.decrypt(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(DataSourceAutoConfiguration.class,
                        DataSourceTransactionManagerAutoConfiguration.class, MybatisAutoConfiguration.class))
                .withUserConfiguration(UserTransactionConfiguration.class)
                .withBean("aesCrypter", Crypter.class, () -> crypter)
                .withPropertyValues("spring.datasource.url=" + MYSQL.getJdbcUrl(),
                        "spring.datasource.username=" + MYSQL.getUsername(),
                        "spring.datasource.password=" + MYSQL.getPassword())
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    assertions.accept(context.getBean(UserComponent.class));
                });
    }

    /**
     * ユーザ・ファイル設定・目標の登録に必要な値を用意する。
     *
     * @param mailAddress
     *     テストケースを識別するメールアドレス
     * @param goalWeight
     *     MySQLで保存または拒否される目標体重
     * @return ユーザ登録データ
     */
    private UserDto user(String mailAddress, String goalWeight) {
        var dto = new UserDto();
        dto.setMailAddress(mailAddress);
        dto.setPassword("fixture-password");
        dto.setBirthDate(LocalDate.of(1990, 1, 1));
        dto.setGenderType("1");
        dto.setDeleteFlag(false);
        dto.setHeaderFlag(false);
        dto.setFooterFlag(false);
        dto.setMaskFlag(false);
        dto.setEnclosureCharFlag(false);
        dto.setGoalWeight(new BigDecimal(goalWeight));
        return dto;
    }
}
