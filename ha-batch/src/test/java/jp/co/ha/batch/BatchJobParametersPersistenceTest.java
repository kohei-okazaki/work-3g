package jp.co.ha.batch;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.UUID;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.batch.autoconfigure.BatchAutoConfiguration;
import org.springframework.boot.batch.autoconfigure.BatchJobLauncherAutoConfiguration;
import org.springframework.boot.batch.autoconfigure.JobLauncherApplicationRunner;
import org.springframework.boot.batch.jdbc.autoconfigure.BatchJdbcAutoConfiguration;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.zaxxer.hikari.HikariDataSource;

import jp.co.ha.batch.listener.BatchJobListener;
import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;

/**
 * Flywayで準備したDBに、Spring Batchのステップと実行パラメータが自動構成を使って書き込まれることを検証する。
 *
 * @version 1.0.0
 */
public class BatchJobParametersPersistenceTest {

    /** アプリケーション起動テストからパラメータ保存用ジョブを隔離するプロファイル。 */
    private static final String FIXTURE_PROFILE = "batch-persistence-test";

    /**
     * 異なる実行 ID で同じジョブを二度起動し、最初の起動で記録した実行が DB に残ることを確認する。
     */
    @Test
    void shellRunIdIsPersistedAcrossApplicationRestartsAndMatchesSlackExecutionId() {
        String url = "jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1";
        DataSource dataSource = new DriverManagerDataSource(url, "sa", "");
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        ApplicationContextRunner runner = new ApplicationContextRunner()
                .withConfiguration(
                        AutoConfigurations.of(DataSourceAutoConfiguration.class,
                                DataSourceTransactionManagerAutoConfiguration.class,
                                FlywayAutoConfiguration.class,
                                BatchAutoConfiguration.class,
                                BatchJdbcAutoConfiguration.class,
                                BatchJobLauncherAutoConfiguration.class))
                .withInitializer(context -> {
                    context.getEnvironment().addActiveProfile(FIXTURE_PROFILE);
                    context.getBeanFactory().registerSingleton("slack",
                            mock(SlackApiComponent.class));
                })
                .withUserConfiguration(TestBatchConfiguration.class)
                .withPropertyValues("spring.datasource.url=" + url,
                        "spring.flyway.locations=classpath:db/batch-test",
                        "spring.batch.jdbc.initialize-schema=never",
                        "spring.batch.job.name=parameterPersistenceJob");
        try {
            runAndVerify(runner, jdbc, "20261122120000123456789-1001");
            long firstId = jdbc.queryForObject(
                    "SELECT MAX(JOB_EXECUTION_ID) FROM BATCH_JOB_EXECUTION", Long.class);

            runAndVerify(runner, jdbc, "20261122120100987654321-1002");

            assertEquals(2, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM BATCH_JOB_EXECUTION", Integer.class));
            assertTrue(jdbc.queryForObject(
                    "SELECT MAX(JOB_EXECUTION_ID) FROM BATCH_JOB_EXECUTION",
                    Long.class) > firstId);
        } finally {
            jdbc.execute("SHUTDOWN");
        }
    }

    /**
     * 新しいアプリケーションコンテキストでジョブを起動し、DB のパラメータと Slack 通知の実行 ID を照合する。
     *
     * @param runner
     *     ジョブを起動するアプリケーションコンテキストの設定
     * @param jdbc
     *     実行履歴を照会する JDBC テンプレート
     * @param runId
     *     今回の実行を識別するシェル由来のパラメータ
     */
    private void runAndVerify(ApplicationContextRunner runner, JdbcTemplate jdbc,
            String runId) {
        runner.run(context -> {
            assertNull(context.getStartupFailure());
            var dataSource = assertInstanceOf(HikariDataSource.class,
                    context.getBean(DataSource.class));
            var flyway = context.getBean(Flyway.class);
            assertSame(dataSource, flyway.getConfiguration().getDataSource());
            assertEquals(1, flyway.info().applied().length);
            context.getBean(JobLauncherApplicationRunner.class)
                    .run(new DefaultApplicationArguments(
                            "--spring.batch.job.name=parameterPersistenceJob",
                            "d=20261122", "run.id=" + runId));

            long executionId = jdbc.queryForObject("""
                    SELECT JOB_EXECUTION_ID FROM BATCH_JOB_EXECUTION_PARAMS
                    WHERE PARAMETER_NAME = 'run.id' AND PARAMETER_VALUE = ?
                    """, Long.class, runId);
            assertEquals("java.lang.String", jdbc.queryForObject("""
                    SELECT PARAMETER_TYPE FROM BATCH_JOB_EXECUTION_PARAMS
                    WHERE JOB_EXECUTION_ID = ? AND PARAMETER_NAME = 'run.id'
                    """, String.class, executionId));
            assertEquals("20261122", jdbc.queryForObject("""
                    SELECT PARAMETER_VALUE FROM BATCH_JOB_EXECUTION_PARAMS
                    WHERE JOB_EXECUTION_ID = ? AND PARAMETER_NAME = 'd'
                    """, String.class, executionId));
            assertEquals("COMPLETED", jdbc.queryForObject(
                    "SELECT STATUS FROM BATCH_JOB_EXECUTION WHERE JOB_EXECUTION_ID = ?",
                    String.class, executionId));
            assertEquals(1, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM STEP_WRITE WHERE RUN_ID = ?", Integer.class,
                    runId));
            verify(context.getBean(SlackApiComponent.class)).send(ContentType.BATCH,
                    "id=%s, name=parameterPersistenceJob, status=COMPLETED"
                            .formatted(executionId));
        });
    }

    /**
     * ジョブパラメータの保存と完了通知だけを検証できるバッチ構成を定義する。
     *
     * @version 1.0.0
     */
    @TestConfiguration(proxyBeanMethods = false)
    @Profile(FIXTURE_PROFILE)
    public static class TestBatchConfiguration {

        /**
         * ジョブ実行 ID を含む完了通知を送るバッチリスナーを生成する。
         *
         * @param slack
         *     ジョブの通知内容を検証するためのモック
         * @param messageSource
         *     失敗時に通知するメッセージの取得先
         * @return テストジョブに登録する通知リスナー
         */
        @Bean
        BatchJobListener listener(SlackApiComponent slack, MessageSource messageSource) {
            return new BatchJobListener(slack, messageSource);
        }

        /**
         * ジョブリポジトリと同じDataSourceに、ステップのトランザクション内で実行IDを書き込む。
         *
         * @param repository
         *     ステップの実行状態を保存するジョブリポジトリ
         * @param transactionManager
         *     ステップ実行中のトランザクションを管理するコンポーネント
         * @param dataSource
         *     ステップの書き込み先となる自動構成DataSource
         * @return 実行パラメータの永続化を確認するテスト用ステップ
         */
        @Bean
        @SuppressWarnings("unused")
        Step parameterPersistenceStep(JobRepository repository,
                PlatformTransactionManager transactionManager, DataSource dataSource) {
            var manager = assertInstanceOf(JdbcTransactionManager.class,
                    transactionManager);
            assertSame(dataSource, manager.getDataSource());
            var jdbc = new JdbcTemplate(dataSource);
            return new StepBuilder("parameterPersistenceStep", repository)
                    .tasklet((contribution, context) -> {
                        assertTrue(TransactionSynchronizationManager
                                .hasResource(dataSource));
                        jdbc.update("INSERT INTO STEP_WRITE (RUN_ID) VALUES (?)",
                                context.getStepContext().getJobParameters()
                                        .get("run.id"));
                        return RepeatStatus.FINISHED;
                    }, transactionManager)
                    .build();
        }

        /**
         * 実行パラメータを DB に記録し、完了通知を送るテストジョブを組み立てる。
         *
         * @param repository
         *     ジョブの実行履歴を保存するジョブリポジトリ
         * @param parameterPersistenceStep
         *     ジョブを正常終了させるテスト用ステップ
         * @param listener
         *     実行 ID を含む通知を送るリスナー
         * @return ジョブランチャーが実行するテストジョブ
         */
        @Bean
        Job parameterPersistenceJob(JobRepository repository,
                Step parameterPersistenceStep,
                BatchJobListener listener) {
            return new JobBuilder("parameterPersistenceJob", repository)
                    .listener(listener)
                    .start(parameterPersistenceStep)
                    .build();
        }
    }
}
