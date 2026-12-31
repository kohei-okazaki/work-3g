package jp.co.ha.batch.monthlyHealthInfoSummary;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.GZIPInputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.batch.infrastructure.item.ExecutionContext;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import jp.co.ha.batch.base.BatchProperties;
import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.io.file.csv.model.MonthlyHealthInfoSummaryModel;
import jp.co.ha.common.aws.AwsS3Component;

/**
 * 対象月の健康情報が 0 件でも、列順を維持した CSV ヘッダーがアップロードされることを確認する。
 *
 * @version 1.0.0
 */
public class MonthlyHealthInfoSummaryWriterTest {

    /** ジョブパラメータで指定する集計対象月 */
    private static final String TARGET_DATE = "202601";
    /** 集計対象の年と月に対応する圧縮 CSV のアップロード先 */
    private static final String EXPECTED_S3_KEY = "monthly/healthinfo/year=2026/202601.csv.gz";
    /** データが 0 件の場合にも出力する CSV の列名と順序 */
    private static final String EXPECTED_HEADER = String.join(",",
            "seqUserId", "height", "weight", "bmi", "standardWeight",
            "healthInfoRegDate", "seqBmiRangeMtId", "regDate", "updateDate",
            "bodyFatPercentage", "muscleMass", "waistCircumference")
            + System.lineSeparator();

    /** CSV と圧縮ファイルの出力および削除を確認する一時ディレクトリ */
    @TempDir
    private Path tempDir;

    /**
     * 件数が 0 件の場合に、ヘッダーのみの圧縮 CSV をアップロードして通知し、元の CSV を削除することを確認する。
     *
     * @throws Exception
     *     CSV の生成または読み込みに失敗した場合
     */
    @Test
    public void uploadsHeaderOnlyCsvWhenNoItemsWereWritten() throws Exception {

        BatchProperties properties = new BatchProperties();
        BatchProperties.MonthlyHealthInfoSummary summary = new BatchProperties.MonthlyHealthInfoSummary();
        summary.setTempDirPath(tempDir.toString());
        properties.setMonthlyHealthInfoSummary(summary);

        AwsS3Component s3 = mock(AwsS3Component.class);
        SlackApiComponent slack = mock(SlackApiComponent.class);
        AtomicReference<String> uploadedContent = new AtomicReference<>();
        doAnswer(invocation -> {
            File gzipFile = invocation.getArgument(1);
            try (GZIPInputStream input = new GZIPInputStream(
                    java.nio.file.Files.newInputStream(gzipFile.toPath()))) {
                uploadedContent
                        .set(new String(input.readAllBytes(), StandardCharsets.UTF_8));
            }
            return null;
        }).when(s3).putFile(eq(EXPECTED_S3_KEY), any(File.class));

        StepExecution stepExecution = mock(StepExecution.class);
        when(stepExecution.getStatus()).thenReturn(BatchStatus.COMPLETED);
        when(stepExecution.getWriteCount()).thenReturn(0L);

        MonthlyHealthInfoSummaryWriter writer = new MonthlyHealthInfoSummaryWriter(
                properties, s3, slack, TARGET_DATE);
        writer.beforeStep(stepExecution);
        writer.open(new ExecutionContext());
        assertThat(writer.afterStep(stepExecution)).isEqualTo(ExitStatus.COMPLETED);
        writer.close();

        assertThat(uploadedContent.get()).isEqualTo(EXPECTED_HEADER);
        verify(s3).putFile(eq(EXPECTED_S3_KEY), any(File.class));
        verify(slack).sendFile(eq(SlackApiComponent.ContentType.BATCH), any(File.class),
                any(String.class));
        assertThat(tempDir.resolve(TARGET_DATE + ".csv")).doesNotExist();
        assertThat(tempDir.resolve(TARGET_DATE + ".csv.gz")).doesNotExist();
    }

    /**
     * ロールバックした明細を再送してもCSVには確定した一件だけが残り、 S3障害時は通知せず再確認用のファイルを残す。
     *
     * @throws Exception
     *     ファイルの作成または読み取りに失敗した場合
     */
    @Test
    public void retriesRolledBackRowAndKeepsFilesOnUploadFailure() throws Exception {
        var properties = new BatchProperties();
        var summary = new BatchProperties.MonthlyHealthInfoSummary();
        summary.setTempDirPath(tempDir.toString());
        properties.setMonthlyHealthInfoSummary(summary);
        AwsS3Component s3 = mock();
        SlackApiComponent slack = mock();
        doThrow(new IllegalStateException("S3")).when(s3).putFile(eq(EXPECTED_S3_KEY),
                any(File.class));
        StepExecution step = mock();
        when(step.getStatus()).thenReturn(BatchStatus.COMPLETED);
        var writer = new MonthlyHealthInfoSummaryWriter(properties, s3, slack,
                TARGET_DATE);
        writer.beforeStep(step);
        writer.open(new ExecutionContext());
        var row = new MonthlyHealthInfoSummaryModel();
        row.setSeqUserId(17L);
        var manager = new JdbcTransactionManager(
                new DriverManagerDataSource("jdbc:h2:mem:", "sa", ""));
        var transaction = new TransactionTemplate(manager);
        try {
            for (boolean rollback : new boolean[] { true, false }) {
                transaction.executeWithoutResult(status -> {
                    try {
                        writer.write(Chunk.of(row));
                    } catch (Exception e) {
                        throw new IllegalStateException(e);
                    }
                    if (rollback) {
                        status.setRollbackOnly();
                    }
                });
            }
            assertThat(writer.afterStep(step)).isEqualTo(ExitStatus.FAILED);
        } finally {
            writer.close();
        }
        verify(s3).putFile(eq(EXPECTED_S3_KEY), any(File.class));
        verifyNoInteractions(slack);
        assertThat(Files.readAllLines(tempDir.resolve(TARGET_DATE + ".csv")))
                .containsExactly(EXPECTED_HEADER.stripTrailing(), "17,,,,,,,,,,,");
        assertThat(tempDir.resolve(TARGET_DATE + ".csv.gz")).isNotEmptyFile();
        verify(step).upgradeStatus(BatchStatus.FAILED);
        verify(step).addFailureException(isA(IllegalStateException.class));
    }

    /**
     * ステップ失敗時は途中まで作成したファイルを配信しない。
     *
     * @throws Exception
     *     ファイルの作成に失敗した場合
     */
    @Test
    public void skipsUploadAfterFailedStep() throws Exception {
        var properties = new BatchProperties();
        var summary = new BatchProperties.MonthlyHealthInfoSummary();
        summary.setTempDirPath(tempDir.toString());
        properties.setMonthlyHealthInfoSummary(summary);
        AwsS3Component s3 = mock();
        SlackApiComponent slack = mock();
        StepExecution step = mock();
        when(step.getStatus()).thenReturn(BatchStatus.FAILED);
        var writer = new MonthlyHealthInfoSummaryWriter(properties, s3, slack,
                TARGET_DATE);
        writer.beforeStep(step);
        writer.open(new ExecutionContext());
        assertThat(writer.afterStep(step)).isEqualTo(ExitStatus.FAILED);
        writer.close();
        verifyNoInteractions(s3, slack);
    }
}
