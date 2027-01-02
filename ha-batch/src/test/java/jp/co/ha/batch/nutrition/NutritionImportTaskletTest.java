package jp.co.ha.batch.nutrition;

import static jp.co.ha.batch.base.BatchConfigConst.*;
import static jp.co.ha.batch.nutrition.FoodTableFixture.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobInstance;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.scope.context.StepContext;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.boot.batch.autoconfigure.JobExecutionEvent;

import jp.co.ha.business.food.dto.FoodImportCheck;
import jp.co.ha.business.food.service.FoodImportService;
import jp.co.ha.common.aws.AwsProperties;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.db.dto.FoodImportCounts;
import jp.co.ha.db.dto.FoodImportResult;
import jp.co.ha.db.entity.FoodImportHistory;

/**
 * 起動元から見える取込結果と、失敗した工程の記録を検証する。
 *
 * @version 1.0.0
 */
public class NutritionImportTaskletTest {

    /** 取込時に指定する原本 */
    private static final String KEY = "foods/import/main.xlsx";
    /** 共通部品の原本取得を置き換える */
    private final AwsS3Component s3 = mock(AwsS3Component.class);
    /** 試行単位で応答を切り替える業務処理 */
    private final FoodImportService importService = mock(FoodImportService.class);
    /** 食品2行用の独立した期待分布 */
    private final FoodImportCheck check = new FoodImportCheck(Map.of("01", 2L), FoodTableLayout.EXPECTED.units(),
            STATUSES);

    /**
     * 承認済みの原本だけを解析して、全件登録の結果を返す。
     *
     * @throws Exception
     *     合成原本の作成に失敗した場合
     */
    @Test
    void returnsCommittedIdentifiers() throws Exception {
        var bytes = book(sheet -> cell(sheet, "G13").setCellValue("98"));
        var execution = run(bytes, "RUNNING", "SUCCESS");
        var order = inOrder(importService, s3);
        order.verify(s3).findObjectETag(KEY);
        order.verify(importService).start(argThat(source -> source.getJobExecutionId() == 27L
                && source.getBucketName().equals("configured") && source.getObjectKey().equals(KEY)
                && source.getFileName().equals("main.xlsx") && UUID.fromString(source.getRequestId()).version() == 4));
        order.verify(s3).getS3ObjectByKey(KEY, FoodTableParser.MAX_BYTES);
        order.verify(importService).recordChecksum(eq(42L), eq(FoodTableParser.digest(bytes)),
                argThat(source -> source.updatedOn().equals(FoodTableLayout.UPDATED_ON) && source.correctionNo() == 2));
        order.verify(importService).replace(eq(42L), any(),
                argThat(table -> table.foods().size() == 2 && table.values().size() == 106),
                eq(check), eq(12));
        order.verify(importService).findResult(42L);
        assertEquals("SUCCESS", execution.getExecutionContext().getString("status"));
        assertEquals(42L, execution.getExecutionContext().getLong("importId"));
        assertFalse(execution.getExecutionContext().containsKey("targetDate"));
        verifyNoMoreInteractions(s3);
    }

    /** 処理権が取れなければ解析・登録を始めずに異常終了する。 */
    @Test
    void stopsOnConflict() {
        when(importService.start(any())).thenThrow(new IllegalStateException("取込競合"));
        assertThrows(IllegalStateException.class, () -> run(new byte[] { 1 }, "FAILED", "FAILED"));
        verify(importService, never()).replace(anyLong(), any(), any(), any(), anyInt());
    }

    /**
     * 行の異常では入力値を保存せず、照合位置と不正行数だけを残す。
     *
     * @throws Exception
     *     合成原本の作成に失敗した場合
     */
    @Test
    void recordsRowFailureBeforeReplacement() throws Exception {
        byte[] bytes = book(sheet -> cell(sheet, "G13").setCellValue("不正な入力"));
        assertThrows(IllegalStateException.class, () -> run(bytes, "RUNNING", "FAILED"));
        verify(importService).fail(eq(42L), eq(new FoodImportCounts(2, 0, 1, 12)),
                eq("表全体!G13 ENERC_KCAL"), argThat(reason -> !reason.contains("不正な入力")));
        verify(importService, never()).replace(anyLong(), any(), any(), any(), anyInt());
    }

    /**
     * 取得できない原本は業務履歴に残し、別の原本を取得しない。
     *
     * @throws BaseException
     *     取得呼出しを検証できない場合
     */
    @Test
    void stopsBeforeStagingOnInputErrors() throws BaseException {
        assertThrows(IllegalStateException.class, () -> run(null, "RUNNING", "FAILED"));
        verify(importService).fail(eq(42L), any(), eq("INPUT"), contains("SystemException"));
        verify(importService, never()).replace(anyLong(), any(), any(), any(), anyInt());
        verify(s3).findObjectETag(KEY);
        verify(s3).getS3ObjectByKey(KEY, FoodTableParser.MAX_BYTES);
    }

    /** 読込上限を超えた原本の一部をチェックサムとして登録しない。 */
    @Test
    void refusesOversizedFiles() {
        assertThrows(IllegalStateException.class, () -> run(new byte[FoodTableParser.MAX_BYTES + 1], "RUNNING", "FAILED"));
        verify(importService).fail(eq(42L), any(), eq("INPUT"), contains("サイズ上限"));
        verify(importService, never()).replace(anyLong(), any(), any(), any(), anyInt());
    }

    /** 未承認の内容ではマスタを更新しない。 */
    @Test
    void refusesUnknownFiles() {
        byte[] unknown = { 8 };
        assertThrows(IllegalStateException.class, () -> run(unknown, "UNKNOWN", "FAILED"));
        verify(importService).recordChecksum(42L, FoodTableParser.digest(unknown), null);
        verify(importService).fail(eq(42L), any(), eq("SHA-256"), anyString());
        verify(importService, never()).replace(anyLong(), any(), any(), any(), anyInt());
    }

    /**
     * 手動起動の未配置と権限不足を区別し、どちらも異常とする。
     *
     * @throws BaseException
     *     一覧の照会に失敗した場合
     */
    @Test
    void failsForMissingOrDeniedInput() throws BaseException {
        var aws = mock(AwsProperties.class);
        when(aws.backet()).thenReturn("configured");
        var revision = new NutritionImportConfig().march2026Revision("https://example.invalid");
        var tasklet = new NutritionImportTasklet(importService, s3, aws, List.of(revision));
        var parameters = new JobParametersBuilder().addString("run.id", "run")
                .toJobParameters();
        var execution = new JobExecution(27L, new JobInstance(1L, NUTRITION_IMPORT_JOB_NAME), parameters);
        var step = new StepExecution(0L, NUTRITION_IMPORT_STEP_NAME, execution);
        var context = new ChunkContext(new StepContext(step));
        String key = "foods/import/" + revision.fileName();
        var denied = new SystemException(new IOException("denied"));
        when(s3.findObjectETag(key)).thenReturn(null).thenThrow(denied);
        var missing = assertThrows(IllegalStateException.class,
                () -> tasklet.execute(step.createStepContribution(), context));
        assertTrue(missing.getMessage().contains("status=NO_INPUT"));
        assertEquals("NO_INPUT", execution.getExecutionContext().getString("status"));
        assertFalse(execution.getExecutionContext().containsKey("importId"));
        assertSame(denied, assertThrows(SystemException.class,
                () -> tasklet.execute(step.createStepContribution(), context)));
        verify(s3, times(2)).findObjectETag(key);
        verifyNoMoreInteractions(s3);
        verifyNoInteractions(importService);
    }

    /** 取込ジョブの異常だけをプロセスの異常終了へ伝える。 */
    @Test
    void onlyPropagatesUnsuccessfulImports() {
        var config = new NutritionImportConfig();
        var parameters = new JobParametersBuilder().toJobParameters();
        var execution = new JobExecution(1L, new JobInstance(1L, NUTRITION_IMPORT_JOB_NAME), parameters);
        execution.setStatus(BatchStatus.FAILED);
        assertThrows(IllegalStateException.class, () -> config.verifyImportExit(new JobExecutionEvent(execution)));
        execution.setStatus(BatchStatus.COMPLETED);
        config.verifyImportExit(new JobExecutionEvent(execution));
        var other = new JobExecution(2L, new JobInstance(2L, HEALTH_CHECK_BACTH_JOB_NAME), parameters);
        other.setStatus(BatchStatus.FAILED);
        config.verifyImportExit(new JobExecutionEvent(other));
    }

    /**
     * 合成ブックを用意し、起動情報を渡して直接ステップの処理を実行する。
     *
     * @param bytes
     *     入力原本。未指定で取得失敗
     * @param preparation
     *     準備結果。UNKNOWN の場合は承認情報なし
     * @param status
     *     確定後の取込結果
     * @return 実行情報
     * @throws BaseException
     *     代替応答の準備に失敗した場合
     */
    private JobExecution run(byte[] bytes, String preparation, String status) throws BaseException {
        var aws = mock(AwsProperties.class);
        when(aws.backet()).thenReturn("configured");
        when(s3.findObjectETag(KEY)).thenReturn("etag");
        var read = when(s3.getS3ObjectByKey(KEY, FoodTableParser.MAX_BYTES));
        if (bytes == null) {
            read.thenThrow(new SystemException(new IOException("unavailable")));
        } else {
            read.thenReturn(bytes);
        }
        String checksum = bytes == null || "UNKNOWN".equals(preparation) ? "0".repeat(64) : FoodTableParser.digest(bytes);
        var revisions = List.of(new FoodTableRevision("main.xlsx", checksum, FoodTableLayout.UPDATED_ON,
                FoodTableLayout.UPDATED_ON, 2, check, "https://example.invalid", "試験用"));
        if (!"FAILED".equals(preparation)) {
            when(importService.start(any(FoodImportHistory.class))).thenReturn(42L);
        }
        var committed = mock(FoodImportResult.class);
        when(committed.requestId()).thenReturn("request");
        when(committed.importId()).thenReturn(42L);
        when(committed.importStatus()).thenReturn(status);
        when(importService.findResult(42L)).thenReturn(committed);
        var parameters = new JobParametersBuilder().addString("run.id", "1")
                .toJobParameters();
        var execution = new JobExecution(27L, new JobInstance(1L, NUTRITION_IMPORT_JOB_NAME), parameters);
        var step = new StepExecution(0L, NUTRITION_IMPORT_STEP_NAME, execution);
        var tasklet = new NutritionImportTasklet(importService, s3, aws, revisions);
        assertEquals(RepeatStatus.FINISHED, tasklet.execute(step.createStepContribution(),
                new ChunkContext(new StepContext(step))));
        return execution;
    }
}
