package jp.co.ha.batch.healthcheck;

import static jp.co.ha.batch.base.BatchConfigConst.*;
import static jp.co.ha.batch.healthcheck.BaseHealthCheckApiTasklet.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Properties;
import java.util.UUID;

import javax.sql.DataSource;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.configuration.support.MapJobRegistry;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobInstance;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.launch.support.JobOperatorFactoryBean;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.repository.support.JdbcJobRepositoryFactoryBean;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.scope.context.StepContext;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.transaction.PlatformTransactionManager;

import jp.co.ha.batch.listener.BatchJobListener;
import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.exception.BusinessErrorCode;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.io.file.properties.HealthInfoProperties;
import jp.co.ha.common.aws.AwsSesComponent;
import jp.co.ha.common.aws.AwsSystemsManagerComponent;
import jp.co.ha.common.log.Logger.LogLevel;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * アプリ API と管理者 API の通知完了後にヘルスチェックジョブの成否を確定し、結果を DB に保存することを確認する。
 *
 * @version 1.0.0
 */
public class HealthCheckBatchJobTest {

    /** アプリ API の疎通結果を切り替えるモック */
    private final ActuatorHealthCheckClient appApiClient = mock(
            ActuatorHealthCheckClient.class);
    /** 管理者 API の疎通結果を切り替えるモック */
    private final ActuatorHealthCheckClient rootApiClient = mock(
            ActuatorHealthCheckClient.class);
    /** 疎通確認ごとの通信ログ登録を検証するモック */
    private ApiLogComponent apiLogComponent = mock(ApiLogComponent.class);
    /** 両 API の疎通結果が順に通知されることを検証するモック */
    private SlackApiComponent slack = mock(SlackApiComponent.class);
    /** 失敗時に運用担当者へメールが送られることを検証するモック */
    private AwsSesComponent ses = mock(AwsSesComponent.class);
    /** 異常通知の送信先を固定するための設定取得モック */
    private AwsSystemsManagerComponent ssm = mock(AwsSystemsManagerComponent.class);
    /** 両 API の確認後に起動された終了処理を検証するモック */
    private final BatchJobListener jobListener = mock(BatchJobListener.class);
    /** 初回実行と再実行で同じジョブインスタンスを特定するパラメータ */
    private final JobParameters jobParameters = new JobParametersBuilder()
            .addString("run.id", "health-check-test")
            .toJobParameters();

    /** H2 に保存されたジョブとステップの実行履歴を確認する JDBC テンプレート */
    private JdbcTemplate jdbc;
    /** テストスレッドでジョブを起動または再実行するオペレーター */
    private JobOperator operator;
    /** 本番と同じステップ遷移で疎通確認を行うテスト対象ジョブ */
    private Job job;

    /**
     * テストごとに独立した H2 データベースを初期化し、ヘルスチェックジョブと同期実行用のオペレーターを用意する。
     *
     * @throws Exception
     *     ジョブリポジトリまたはオペレーターの初期化に失敗した場合
     */
    @BeforeEach
    void setUp() throws Exception {
        DataSource dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        jdbc = new JdbcTemplate(dataSource);
        new ResourceDatabasePopulator(new ClassPathResource(
                "org/springframework/batch/core/schema-h2.sql")).execute(dataSource);
        PlatformTransactionManager transactionManager = new DataSourceTransactionManager(
                dataSource);
        JdbcJobRepositoryFactoryBean repositoryFactory = new JdbcJobRepositoryFactoryBean();
        repositoryFactory.setDataSource(dataSource);
        repositoryFactory.setTransactionManager(transactionManager);
        repositoryFactory.afterPropertiesSet();
        JobRepository repository = repositoryFactory.getObject();

        when(apiLogComponent.transactionId()).thenReturn("health-check-transaction");
        when(ssm.getValue(AwsSystemsManagerComponent.KEY_SYSTEM_MAILADDRESS))
                .thenReturn("system@example.test");

        HealthInfoProperties properties = new HealthInfoProperties(
                "", "", "", "https://app.example.test:8081/api/",
                "https://root.example.test:8082/api/root/",
                "", false);
        AppApiHealthCheckTasklet appTasklet = new AppApiHealthCheckTasklet(apiLogComponent,
                properties, appApiClient);
        RootApiHealthCheckTasklet rootTasklet = new RootApiHealthCheckTasklet(apiLogComponent,
                properties, rootApiClient);
        HealthCheckNotifyTasklet notifyTasklet = new HealthCheckNotifyTasklet(
                ssm, ses, slack);

        // 基底ConfigのComponentScanを起動せず、実際のStepとFlowを組み立てる。
        HealthCheckConfig configuration = new HealthCheckConfig(appTasklet, rootTasklet,
                notifyTasklet,
                new HealthCheckResultTasklet());
        Step appStep = configuration.appApiHealthCheckStep(repository,
                transactionManager);
        Step rootStep = configuration.rootApihealthCheckStep(repository,
                transactionManager);
        Step notifyStep = configuration.healthCheckNotifyStep(repository,
                transactionManager);
        Step resultStep = configuration.healthCheckResultStep(repository,
                transactionManager);
        job = configuration.healthCheckBatchJob(repository, appStep, rootStep, notifyStep,
                resultStep, jobListener);

        MapJobRegistry registry = new MapJobRegistry();
        registry.register(job);
        JobOperatorFactoryBean operatorFactory = new JobOperatorFactoryBean();
        operatorFactory.setJobRepository(repository);
        operatorFactory.setJobRegistry(registry);
        operatorFactory.setTaskExecutor(new SyncTaskExecutor());
        operatorFactory.afterPropertiesSet();
        operator = operatorFactory.getObject();
    }

    /**
     * 次のテストに実行履歴が残らないよう、初期化済みの H2 データベースを停止する。
     */
    @AfterEach
    void tearDown() {
        if (jdbc != null) {
            jdbc.execute("SHUTDOWN");
        }
    }

    /**
     * 高頻度の定期起動では疎通成功を Slack に送信しない。
     *
     * @throws Exception
     *     疎通確認が失敗した場合
     */
    @Test
    void scheduledSuccessIsSilent() throws Exception {
        stubResults(false, false);
        var parameters = new JobParametersBuilder(jobParameters)
                .addString("scheduledTime", "2027-01-01T00:00:00Z").toJobParameters();
        assertPersistedStatus(operator.start(job, parameters), BatchStatus.COMPLETED);
        verifyNoInteractions(slack, ses);
    }

    /**
     * 両 API の疎通と通知を順に行い、失敗が一件でもあればジョブ全体が異常終了することを確認する。
     *
     * @param appFailure
     *     アプリ API のヘルスチェックを失敗させるかどうか
     * @param rootFailure
     *     管理者 API のヘルスチェックを失敗させるかどうか
     * @param expectedStatus
     *     実行履歴に保存されるべきジョブの終了状態
     * @throws Exception
     *     ジョブの起動またはエラー文言の読み込みに失敗した場合
     */
    @ParameterizedTest(name = "appFailure={0}, rootFailure={1}: {2}")
    @CsvSource({
            "false, false, COMPLETED",
            "true, false, FAILED",
            "false, true, FAILED",
            "true, true, FAILED"
    })
    void recordsOverallStatusAfterCheckingAndNotifyingBothApis(
            boolean appFailure, boolean rootFailure, BatchStatus expectedStatus)
            throws Exception {
        stubResults(appFailure, rootFailure);

        JobExecution execution = operator.start(job, jobParameters);

        assertPersistedStatus(execution, expectedStatus);
        assertEquals(appFailure, execution.getExecutionContext().get(KEY_APP_API_FAILED));
        assertEquals(rootFailure,
                execution.getExecutionContext().get(KEY_ROOT_API_FAILED));
        assertStepStatus(execution, HEALTH_CHECK_APP_API_STEP_NAME,
                BatchStatus.COMPLETED);
        assertStepStatus(execution, HEALTH_CHECK_ROOT_API_STEP_NAME,
                BatchStatus.COMPLETED);
        assertStepStatus(execution, HEALTH_CHECK_RESULT_STEP_NAME, expectedStatus);
        assertEquals(2, jdbc.queryForObject("""
                SELECT COUNT(*) FROM BATCH_STEP_EXECUTION
                WHERE JOB_EXECUTION_ID = ? AND STEP_NAME = ? AND STATUS = 'COMPLETED'
                """, Integer.class, execution.getId(), HEALTH_CHECK_NOTIFY_STEP_NAME));

        var ordered = inOrder(appApiClient, rootApiClient, slack);
        ordered.verify(appApiClient).isUp(argThat(connection -> connection.getUrlSupplier()
                .get()
                .equals("https://app.example.test:8081/actuator/health/liveness")));
        ordered.verify(slack).send(ContentType.BATCH,
                appFailure ? "healthinfo api server down" : "healthinfo api server up");
        ordered.verify(rootApiClient).isUp(argThat(connection -> connection.getUrlSupplier()
                .get()
                .equals("https://root.example.test:8082/actuator/health/liveness")));
        ordered.verify(slack).send(ContentType.BATCH,
                rootFailure ? "root api server down" : "root api server up");
        verify(apiLogComponent, times(2)).registQueue(isNull());
        verify(ses, times((appFailure ? 1 : 0) + (rootFailure ? 1 : 0)))
                .sendMail(eq("system@example.test"), anyString(),
                        eq(AwsSesComponent.MailTemplateKey.HEALTHINFO_CHECK_TEMPLATE));
        verify(jobListener).afterJob(execution);
        if (expectedStatus == BatchStatus.FAILED) {
            BusinessException failure = execution.getAllFailureExceptions().stream()
                    .filter(BusinessException.class::isInstance)
                    .map(BusinessException.class::cast)
                    .findFirst().orElseThrow();
            assertSame(BusinessErrorCode.HEALTH_CHECK_ERROR, failure.getErrorCode());
            assertEquals(LogLevel.ERROR, failure.getErrorCode().getLogLevel());
            assertEquals(appFailure, failure.getDetail().contains("healthinfo api"));
            assertEquals(rootFailure, failure.getDetail().contains("root api"));

            // Listenerが専用エラーコードに対応する通知メッセージを解決できることを確認する。
            Properties messages = new Properties();
            try (var input = new ClassPathResource("businessErrorCode.properties")
                    .getInputStream()) {
                messages.load(input);
            }
            String message = messages
                    .getProperty(failure.getErrorCode().getOuterErrorCode());
            assertNotNull(message);
            assertFalse(message.isBlank());
        }
    }

    /**
     * 失敗したジョブを再実行すると、同じジョブインスタンスで両 API の疎通確認と通知をやり直すことを確認する。
     *
     * @throws Exception
     *     ジョブの起動または再実行に失敗した場合
     */
    @Test
    void rechecksAndNotifiesBothApisWhenRestartingFailedJobWithSameParameters()
            throws Exception {
        stubResults(true, true);
        JobExecution firstExecution = operator.start(job, jobParameters);
        assertPersistedStatus(firstExecution, BatchStatus.FAILED);

        stubResults(false, false);
        JobExecution restartedExecution = operator.restart(firstExecution);

        assertPersistedStatus(restartedExecution, BatchStatus.COMPLETED);
        assertNotEquals(firstExecution.getId(), restartedExecution.getId());
        assertEquals(firstExecution.getJobInstance(),
                restartedExecution.getJobInstance());
        assertEquals(false,
                restartedExecution.getExecutionContext().get(KEY_APP_API_FAILED));
        assertEquals(false,
                restartedExecution.getExecutionContext().get(KEY_ROOT_API_FAILED));
        verify(appApiClient, times(2)).isUp(any(ApiConnectInfo.class));
        verify(rootApiClient, times(2)).isUp(any(ApiConnectInfo.class));
        verify(slack).send(ContentType.BATCH, "healthinfo api server down");
        verify(slack).send(ContentType.BATCH, "healthinfo api server up");
        verify(slack).send(ContentType.BATCH, "root api server down");
        verify(slack).send(ContentType.BATCH, "root api server up");
    }

    /**
     * 疎通成功後のSlack通知が失敗した場合は異常終了を保存し、同じジョブの再実行で通知をやり直す。
     *
     * @throws Exception
     *     ジョブの起動または再実行に失敗した場合
     */
    @Test
    void restartsAfterNotificationFailureUsingPersistedJobExecution() throws Exception {
        stubResults(false, false);
        var outage = new IllegalStateException("Slack notification unavailable");
        doThrow(outage).doNothing().when(slack).send(ContentType.BATCH,
                "root api server up");

        JobExecution firstExecution = operator.start(job, jobParameters);

        assertPersistedStatus(firstExecution, BatchStatus.FAILED);
        assertEquals(1, jdbc.queryForObject("""
                SELECT COUNT(*) FROM BATCH_STEP_EXECUTION
                WHERE JOB_EXECUTION_ID = ? AND STEP_NAME = ? AND STATUS = 'FAILED'
                """, Integer.class, firstExecution.getId(),
                HEALTH_CHECK_NOTIFY_STEP_NAME));
        assertTrue(firstExecution.getAllFailureExceptions().contains(outage));

        JobExecution restartedExecution = operator.restart(firstExecution);

        assertPersistedStatus(restartedExecution, BatchStatus.COMPLETED);
        assertNotEquals(firstExecution.getId(), restartedExecution.getId());
        assertEquals(firstExecution.getJobInstance(),
                restartedExecution.getJobInstance());
        verify(slack, times(2)).send(ContentType.BATCH, "root api server up");
    }

    /**
     * API が正常応答しても通信ログの登録に失敗した場合は、両 API の通知後にジョブが異常終了することを確認する。
     *
     * @throws Exception
     *     ジョブの起動に失敗した場合
     */
    @Test
    void doesNotMaskUnexpectedCheckStepFailureAfterSuccessfulApiResponses()
            throws Exception {
        stubResults(false, false);
        doThrow(new IllegalStateException("通信ログの登録失敗"))
                .doNothing().when(apiLogComponent).registQueue(isNull());

        JobExecution execution = operator.start(job, jobParameters);

        assertPersistedStatus(execution, BatchStatus.FAILED);
        // Batch 6.0.6のStepState/JobFlowExecutorは失敗後に次のStepへ進むと
        // 直前のStepをABANDONEDにする。最終判定はこの異常状態も検出する。
        assertStepStatus(execution, HEALTH_CHECK_APP_API_STEP_NAME,
                BatchStatus.ABANDONED);
        assertStepStatus(execution, HEALTH_CHECK_ROOT_API_STEP_NAME,
                BatchStatus.COMPLETED);
        assertStepStatus(execution, HEALTH_CHECK_RESULT_STEP_NAME, BatchStatus.FAILED);
        verify(rootApiClient).isUp(any(ApiConnectInfo.class));
        verify(slack).send(ContentType.BATCH, "healthinfo api server up");
        verify(slack).send(ContentType.BATCH, "root api server up");
    }

    /**
     * 結果が未保存または不正な型の場合、その API だけを疎通失敗として報告することを確認する。
     *
     * @param appResultInvalid
     *     アプリ API の結果を不正にするかどうか
     * @param malformed
     *     結果を未保存にせず、真偽値以外で保存するかどうか
     */
    @ParameterizedTest
    @CsvSource({ "true,false", "false,false", "true,true", "false,true" })
    void treatsMissingOrMalformedCheckResultAsFailure(boolean appResultInvalid,
            boolean malformed) {
        JobExecution execution = new JobExecution(1L,
                new JobInstance(1L, "healthCheckBatchJob"), jobParameters);
        var context = execution.getExecutionContext();
        context.put(appResultInvalid ? KEY_ROOT_API_FAILED : KEY_APP_API_FAILED,
                Boolean.FALSE);
        if (malformed) {
            context.put(appResultInvalid ? KEY_APP_API_FAILED : KEY_ROOT_API_FAILED,
                    "false");
        }
        var step = new StepExecution(0L, HEALTH_CHECK_RESULT_STEP_NAME, execution);
        var chunk = new ChunkContext(new StepContext(step));

        BusinessException failure = assertThrows(BusinessException.class,
                () -> new HealthCheckResultTasklet()
                        .execute(step.createStepContribution(), chunk));

        assertSame(BusinessErrorCode.HEALTH_CHECK_ERROR, failure.getErrorCode());
        assertEquals("ヘルスチェックに失敗しました: "
                + (appResultInvalid ? "healthinfo api" : "root api"),
                failure.getDetail());
    }

    /**
     * 指定した成否をアプリ API と管理者 API がそれぞれ返すように設定する。
     *
     * @param appFailure
     *     アプリ API で失敗応答を返すかどうか
     * @param rootFailure
     *     管理者 API で失敗応答を返すかどうか
     */
    private void stubResults(boolean appFailure, boolean rootFailure) {
        when(appApiClient.isUp(any(ApiConnectInfo.class))).thenReturn(!appFailure);
        when(rootApiClient.isUp(any(ApiConnectInfo.class))).thenReturn(!rootFailure);
    }

    /**
     * ジョブの状態と終了コードが期待どおりで、DB にも同じ状態が保存されたことを確認する。
     *
     * @param execution
     *     検証対象のジョブ実行結果
     * @param expectedStatus
     *     期待するジョブの終了状態
     */
    private void assertPersistedStatus(JobExecution execution,
            BatchStatus expectedStatus) {
        assertEquals(expectedStatus, execution.getStatus());
        assertEquals(expectedStatus.name(), execution.getExitStatus().getExitCode());
        assertEquals(expectedStatus.name(), jdbc.queryForObject(
                "SELECT STATUS FROM BATCH_JOB_EXECUTION WHERE JOB_EXECUTION_ID = ?",
                String.class, execution.getId()));
    }

    /**
     * 指定したステップの終了状態が実行履歴に保存されたことを確認する。
     *
     * @param execution
     *     ステップを実行したジョブの結果
     * @param stepName
     *     実行履歴で照合するステップ名
     * @param expectedStatus
     *     期待するステップの終了状態
     */
    private void assertStepStatus(JobExecution execution, String stepName,
            BatchStatus expectedStatus) {
        assertEquals(expectedStatus.name(), jdbc.queryForObject("""
                SELECT STATUS FROM BATCH_STEP_EXECUTION
                WHERE JOB_EXECUTION_ID = ? AND STEP_NAME = ?
                """, String.class, execution.getId(), stepName));
    }
}
