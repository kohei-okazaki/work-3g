package jp.co.ha.batch.analysis;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.GZIPInputStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.batch.infrastructure.item.ExecutionContext;

import jp.co.ha.batch.base.BatchProperties;
import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.io.file.csv.model.DailyBatchLogCsvModel;
import jp.co.ha.common.aws.AwsS3Component;

/**
 * 日次バッチ実行ログのCSV出力と終了状態に応じたファイル処理を検証する。
 *
 * @version 1.0.0
 */
public class DailyBatchLogWriterTest {

    /** ジョブパラメータで指定する処理対象日 */
    private static final String TARGET_DATE = "20260115";
    /** CSV出力ファイルの拡張子を除いた名前 */
    private static final String FILE_NAME = "batch_log";
    /** 正常終了時のアップロード先 */
    private static final String S3_KEY = "analysis/20260115/batch_log.csv.gz";
    /** ヘッダーの列順と、終了日時が未設定のデータ行を含むCSVの期待値 */
    private static final String EXPECTED_CSV = ("jobInstanceId,jobName,startDate,endDate%n"
            + "42,日次集計,2026-01-15 01:02:03,%n").formatted();

    /** CSVとgzipを出力する一時ディレクトリ */
    @TempDir
    private Path tempDir;

    /** アップロード対象のファイルを確認するためのS3モック */
    private AwsS3Component s3 = mock(AwsS3Component.class);
    /** ファイルの送信と通知内容を確認するためのSlackモック */
    private SlackApiComponent slack = mock(SlackApiComponent.class);
    /** 具象Writerのファイル出力を検証するためのインスタンス */
    private DailyBatchLogWriter writer;

    /**
     * 一時ディレクトリに書き込むWriterを準備する。
     *
     * @throws Exception
     *     Writerの初期化に失敗した場合
     */
    @BeforeEach
    public void setUp() throws Exception {
        BatchProperties.DailyBatchLogAnalysis analysis = new BatchProperties.DailyBatchLogAnalysis();
        analysis.setTempDirPath(tempDir.toString());
        analysis.setFileName(FILE_NAME);
        BatchProperties properties = new BatchProperties();
        properties.setDailyBatchLogAnalysis(analysis);

        writer = new DailyBatchLogWriter(properties, s3, slack, TARGET_DATE);
        writer.afterPropertiesSet();
    }

    /**
     * 正常終了時にCSVを上書きし、gzipのアップロードと通知の後にローカルファイルを削除することを検証する。
     *
     * @throws Exception
     *     CSVの入出力またはモックの設定に失敗した場合
     */
    @Test
    public void uploadsCsvAndDeletesLocalFilesOnSuccess() throws Exception {
        Path csvPath = tempDir.resolve(FILE_NAME + ".csv");
        Path gzipPath = tempDir.resolve(FILE_NAME + ".csv.gz");
        Files.writeString(csvPath, "前回のデータ");

        doAnswer(invocation -> {
            File uploadedFile = invocation.getArgument(1);
            assertThat(uploadedFile.toPath()).isEqualTo(gzipPath);
            try (GZIPInputStream input = new GZIPInputStream(
                    Files.newInputStream(gzipPath))) {
                assertThat(new String(input.readAllBytes(), StandardCharsets.UTF_8))
                        .isEqualTo(EXPECTED_CSV);
            }
            return null;
        }).when(s3).putFile(eq(S3_KEY), any(File.class));

        writeCsv(BatchStatus.COMPLETED);

        verify(s3).putFile(S3_KEY, gzipPath.toFile());
        verify(slack).sendFile(SlackApiComponent.ContentType.BATCH, gzipPath.toFile(),
                "S3ファイルアップロード完了. key=" + S3_KEY);
        assertThat(csvPath).doesNotExist();
        assertThat(gzipPath).doesNotExist();
    }

    /**
     * 異常終了時にCSVを保持し、その後の圧縮、アップロード、通知を行わないことを検証する。
     *
     * @throws Exception
     *     CSVの入出力に失敗した場合
     */
    @Test
    public void retainsCsvOnFailure() throws Exception {
        writeCsv(BatchStatus.FAILED);

        assertThat(Files.readString(tempDir.resolve(FILE_NAME + ".csv")))
                .isEqualTo(EXPECTED_CSV);
        assertThat(tempDir.resolve(FILE_NAME + ".csv.gz")).doesNotExist();
        verifyNoInteractions(s3, slack);
    }

    /**
     * 0件でもヘッダーだけの圧縮ファイルを連携する。
     *
     * @throws Exception
     *     日次CSVの生成または読み込みに失敗した場合
     */
    @Test
    public void uploadsHeaderOnlyWhenEmpty() throws Exception {
        StepExecution step = mock(StepExecution.class);
        when(step.getStatus()).thenReturn(BatchStatus.COMPLETED);
        doAnswer(invocation -> {
            File file = invocation.getArgument(1);
            try (var input = new GZIPInputStream(Files.newInputStream(file.toPath()))) {
                assertThat(new String(input.readAllBytes(), StandardCharsets.UTF_8))
                        .isEqualTo("jobInstanceId,jobName,startDate,endDate"
                                + System.lineSeparator());
            }
            return null;
        }).when(s3).putFile(eq(S3_KEY), any(File.class));
        writer.beforeStep(step);
        writer.open(new ExecutionContext());
        assertThat(writer.afterStep(step)).isEqualTo(ExitStatus.COMPLETED);
        writer.close();
        verify(s3).putFile(eq(S3_KEY), any(File.class));
        assertThat(tempDir.resolve(FILE_NAME + ".csv.gz")).doesNotExist();
    }

    /**
     * 日次出力を転送できない場合は後続の JobStep へ進めない。
     *
     * @throws Exception
     *     書出し準備に失敗した場合
     */
    @Test
    void uploadFailureIsRecordedBeforeStepCompletion() throws Exception {
        StepExecution step = mock();
        when(step.getStatus()).thenReturn(BatchStatus.COMPLETED);
        var failure = new IllegalStateException("upload failed");
        doThrow(failure).when(s3).putFile(eq(S3_KEY), any(File.class));
        writer.open(new ExecutionContext());
        assertThat(writer.afterStep(step)).isEqualTo(ExitStatus.FAILED);
        writer.close();
        verify(step).upgradeStatus(BatchStatus.FAILED);
        verify(step).addFailureException(failure);
        verifyNoInteractions(slack);
    }

    /**
     * 終了状態を設定したステップで日次バッチ実行ログを1件出力する。
     *
     * @param status
     *     ステップの終了状態
     * @throws Exception
     *     CSVの出力に失敗した場合
     */
    private void writeCsv(BatchStatus status) throws Exception {
        StepExecution stepExecution = mock(StepExecution.class);
        when(stepExecution.getStatus()).thenReturn(status);
        DailyBatchLogCsvModel log = new DailyBatchLogCsvModel();
        log.setJobInstanceId(42L);
        log.setJobName("日次集計");
        log.setStartDate("2026-01-15 01:02:03");

        writer.beforeStep(stepExecution);
        writer.open(new ExecutionContext());
        try {
            writer.write(new Chunk<>(log));
            var result = writer.afterStep(stepExecution);
            assertThat(result).isEqualTo(status == BatchStatus.COMPLETED ? ExitStatus.COMPLETED : ExitStatus.FAILED);
        } finally {
            writer.close();
        }
    }
}
