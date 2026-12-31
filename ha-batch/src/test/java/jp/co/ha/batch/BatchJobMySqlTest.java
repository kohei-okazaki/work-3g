package jp.co.ha.batch;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.GZIPInputStream;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import jp.co.ha.batch.base.EcsJobRunner;
import jp.co.ha.business.api.healthinfoapp.HealthInfoRegistApi;
import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.track.HealthInfoMigrateApi;
import jp.co.ha.business.dto.ApiLogQueuePayload;
import jp.co.ha.business.io.file.csv.model.MonthlyHealthInfoSummaryModel;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.aws.AwsSqsComponent;

/**
 * 専用 MySQL で単独ジョブを起動し、対象なしの出力、外部送信の有無と異常終了を確認する。
 *
 * @version 1.0.0
 */
@Tag("integration")
@ActiveProfiles("local")
@SpringBootTest(classes = Application.class, webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.batch.job.enabled=false", "spring.batch.job.name=awsSqsImportBatchJob", "spring.flyway.enabled=true",
        "spring.datasource.url=jdbc:tc:mysql:9.7.4.1-work3g.1:///batch_jobs",
        "spring.datasource.driver-class-name=org.testcontainers.jdbc.ContainerDatabaseDriver",
        "spring.datasource.username=", "spring.datasource.password=", "spring.datasource.hikari.minimum-idle=1" })
@MockitoBean(types = SlackApiComponent.class)
public class BatchJobMySqlTest {

    /** 開発環境の入出力先から隔離する */
    @TempDir
    private static Path directory;

    /** 転送失敗時に残る CSV を登録ジョブが再帰検索する JSON 入力から隔離する */
    @TempDir
    private static Path monthlyDirectory;
    /** 実際に登録されたジョブ */
    @Autowired
    private Map<String, Job> jobs;
    /** 実行履歴を記録する起動元 */
    @Autowired
    private JobOperator operator;
    /** 本番と同じ依存を注入して手動で起動する */
    @Autowired
    private AutowireCapableBeanFactory factory;
    /** 処理完了後に履歴を照合する接続 */
    @Autowired
    private JdbcTemplate jdbc;
    /** 健康情報の登録先 */
    @MockitoBean
    private HealthInfoRegistApi registApi;
    /** 健康情報の連携先 */
    @MockitoBean
    private HealthInfoMigrateApi migrateApi;
    /** 送信前の月次ファイルを検査する */
    @MockitoBean
    private AwsS3Component s3;
    /** 空キューと取得エラーを再現する */
    @MockitoBean
    private AwsSqsComponent sqs;

    /**
     * 空の入力ディレクトリと月次の出力先を設定する。
     *
     * @param registry
     *     テスト専用プロパティ
     */
    @DynamicPropertySource
    static void paths(DynamicPropertyRegistry registry) {
        registry.add("ha-batch.health-info-file-regist.file-path", () -> directory.toString());
        registry.add("ha-batch.monthly-health-info-summary.temp-dir-path", () -> monthlyDirectory.toString());
    }

    /**
     * 登録ファイルも連携対象もない場合、外部 API を呼び出さずに正常終了する。
     *
     * @throws Exception
     *     ジョブ実行に失敗した場合
     */
    @Test
    void emptyInputsDoNotCallApis() throws Exception {
        complete("healthInfoFileRegistBatchJob", new JobParametersBuilder());
        complete("healthInfoMigrateBatchJob", new JobParametersBuilder().addString("d", "20990101"));
        verifyNoInteractions(registApi, migrateApi, sqs);
    }

    /**
     * 明細のない月もヘッダーだけの gzip ファイルを1回送る。
     *
     * @throws Exception
     *     ジョブ実行またはファイルの読取に失敗した場合
     */
    @Test
    void emptyMonthUploadsOnlyHeader() throws Exception {
        var csv = new AtomicReference<String>();
        doAnswer(call -> {
            File file = call.getArgument(1);
            try (var gzip = new GZIPInputStream(Files.newInputStream(file.toPath()))) {
                csv.set(new String(gzip.readAllBytes(), StandardCharsets.UTF_8));
            }
            return null;
        }).when(s3).putFile(endsWith("/year=2099/209901.csv.gz"), any(File.class));
        complete("monthlyHealthInfoSummaryBatchJob", new JobParametersBuilder().addString("m", "209901"));
        verify(s3).putFile(anyString(), any(File.class));
        assertEquals(List.of(MonthlyHealthInfoSummaryModel.HEADER), csv.get().lines().toList());
    }

    /**
     * 月次の転送失敗を実行履歴に残し、S3 連携できなかったジョブを成功扱いしない。
     *
     * @throws Exception
     *     単発ジョブの起動に失敗した場合
     */
    @Test
    void monthlyUploadFailureFailsTheJob() throws Exception {
        doThrow(new IllegalStateException("upload failed")).when(s3).putFile(anyString(), any(File.class));
        var params = new JobParametersBuilder().addString("m", "209902").addString("run.id", "upload").toJobParameters();
        var execution = operator.start(jobs.get("monthlyHealthInfoSummaryBatchJob"), params);
        assertEquals(BatchStatus.FAILED, execution.getStatus());
        assertEquals("FAILED", jdbc.queryForObject(
                "SELECT STATUS FROM BATCH_STEP_EXECUTION WHERE JOB_EXECUTION_ID = ?", String.class, execution.getId()));
    }

    /**
     * 空のキューと期限切れデータのない状態で取込・パージを実行する。
     *
     * @throws Exception
     *     ジョブ実行に失敗した場合
     */
    @Test
    void emptyQueueAndPurgeComplete() throws Exception {
        complete("awsSqsImportBatchJob", new JobParametersBuilder().addString("run.id", "empty"));
        verify(sqs).pollQueueBatchWithHandle(anyString(), eq(ApiLogQueuePayload.class), anyInt(), anyInt(), anyInt());
        verifyNoMoreInteractions(sqs);
        complete("dataPurgeBatchJob", new JobParametersBuilder());
    }

    /**
     * 別の DB セッションとの競合、解放後の実行と配送 ID の異なる再送を確認する。
     *
     * @throws Exception
     *     DB またはジョブの起動に失敗した場合
     */
    @Test
    void guardsScheduledAndManualRuns() throws Exception {
        var source = jdbc.getDataSource();
        var runner = factory.createBean(EcsJobRunner.class);
        String time = "scheduledTime=2026-12-31T15:30:00Z";
        try (var other = source.getConnection(); var statement = other.createStatement()) {
            try (var result = statement.executeQuery("SELECT GET_LOCK('ha-batch:awsSqsImportBatchJob', 0)")) {
                assertTrue(result.next());
                assertEquals(1, result.getInt(1));
            }
            try {
                assertThrows(IllegalStateException.class, () -> runner.run("run.id=manual"));
                assertThrows(IllegalStateException.class, () -> runner.run(time, "run.id=first"));
                verifyNoInteractions(sqs);
            } finally {
                statement.execute("SELECT RELEASE_LOCK('ha-batch:awsSqsImportBatchJob')");
            }
        }
        runner.run(time, "run.id=first");
        runner.run(time, "run.id=redelivery");
        verify(sqs).pollQueueBatchWithHandle(anyString(), eq(ApiLogQueuePayload.class), anyInt(), anyInt(), anyInt());
        runner.run("scheduledTime=2026-12-31T15:45:00Z", "run.id=second");
        runner.run("run.id=manual");
        verify(sqs, times(3)).pollQueueBatchWithHandle(anyString(), eq(ApiLogQueuePayload.class), anyInt(), anyInt(), anyInt());
    }

    /**
     * キュー取得不能を0件と区別し、異常終了が DB にも記録されることを確認する。
     *
     * @throws Exception
     *     ジョブの起動に失敗した場合
     */
    @Test
    void failedPollIsRecordedAsFailed() throws Exception {
        when(sqs.pollQueueBatchWithHandle(anyString(), eq(ApiLogQueuePayload.class), anyInt(), anyInt(), anyInt()))
                .thenThrow(new IllegalStateException("poll failed"));
        var parameters = new JobParametersBuilder().addString("run.id", "failure").toJobParameters();
        var execution = operator.start(jobs.get("awsSqsImportBatchJob"), parameters);
        assertEquals(BatchStatus.FAILED, execution.getStatus());
        assertEquals("FAILED", jdbc.queryForObject(
                "SELECT STATUS FROM BATCH_JOB_EXECUTION WHERE JOB_EXECUTION_ID = ?", String.class, execution.getId()));
        verify(sqs, never()).ackOne(anyString(), anyString());
    }

    /**
     * 単独ジョブが実際にステップを実行し、明細を読み書きせずに完了することを確認する。
     *
     * @param name
     *     ジョブ名
     * @param parameters
     *     処理対象を特定する引数
     * @throws Exception
     *     ジョブ実行に失敗した場合
     */
    private void complete(String name, JobParametersBuilder parameters) throws Exception {
        var execution = operator.start(jobs.get(name), parameters.toJobParameters());
        assertEquals(BatchStatus.COMPLETED, execution.getStatus(), name);
        assertEquals(1, execution.getStepExecutions().size(), name);
        var step = execution.getStepExecutions().iterator().next();
        assertEquals(BatchStatus.COMPLETED, step.getStatus(), name);
        assertEquals(0, step.getReadCount(), name);
        assertEquals(0, step.getWriteCount(), name);
    }
}
