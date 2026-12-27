package jp.co.ha.batch.nutrition;

import static jp.co.ha.batch.base.BatchConfigConst.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPInputStream;

import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobInstance;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.scope.context.StepContext;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.boot.batch.autoconfigure.JobExecutionEvent;

import jp.co.ha.business.food.dto.FoodChunk;
import jp.co.ha.business.food.dto.FoodExport;
import jp.co.ha.business.food.service.FoodExportService;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.db.dto.FoodVersionInfo;
import jp.co.ha.db.entity.FoodCategoryMt;
import jp.co.ha.db.entity.FoodMt;
import jp.co.ha.db.entity.FoodNutritionMt;
import jp.co.ha.db.entity.NutrientMt;

/**
 * 食品マスタの列と転送結果、未完了の修復、同日分の上書きを検証する。
 *
 * @version 1.0.0
 */
public class NutritionExportTaskletTest {

    /** 作成日や現在日とは独立した原本の配置日 */
    private static final LocalDate DAY = LocalDate.of(2026, 12, 22);
    /** 原本の配置日の直下に出力する */
    private static final String PREFIX = "analysis/20261222/";
    /** 模擬 S3 に書き込んだ内容 */
    private final Map<String, byte[]> objects = new HashMap<>();
    /** 実際の起動設定 */
    private final NutritionExportConfig config = new NutritionExportConfig();

    /**
     * 引渡しと単独起動の識別パラメータを検証し、任意の出力先は受け付けない。
     *
     * @throws InvalidJobParametersException
     *     正しい引数が拒否された場合
     */
    @Test
    void validatesSourceParameters() throws InvalidJobParametersException {
        config.validate(parameters().toJobParameters());
        config.validate(automatic().toJobParameters());
        for (var builder : List.of(new JobParametersBuilder(), parameters().addString("run.id", " "),
                parameters().addLong("importId", 4L), parameters().addString("importId", "41", false),
                parameters().addString("importId", "0"), parameters().addString("importId", "9223372036854775808"),
                parameters().addString("bucketName", "other"), parameters().addString("targetDate", "20261222"),
                parameters().addString("publishedVersionId", "7"), automatic().addString("targetDate", "20260229"),
                automatic().addString("targetDate", "2026122"), automatic().addString("publishedVersionId", "0"))) {
            assertThrows(InvalidJobParametersException.class, () -> config.validate(builder.toJobParameters()));
        }
    }

    /**
     * 記号・先頭ゼロ・改行・引用符・NULL と原表の注記を照合する。
     *
     * @throws Exception
     *     検査ファイルが読み取れない場合
     */
    @Test
    void publishesOnlyMasterColumnsAndVerifiesResend() throws Exception {
        var files = spy(FoodTableFixture.exportFiles(objects));
        var first = run(files, false);
        assertEquals("EXPORTED", first.getExecutionContext().getString("status"));
        assertEquals(PREFIX, first.getExecutionContext().getString("prefix"));
        assertEquals(Set.of(PREFIX + "food_category.csv.gz", PREFIX + "food.csv.gz",
                PREFIX + "nutrient.csv.gz", PREFIX + "food_nutrition.csv.gz"), objects.keySet());
        assertEquals(41, first.getExecutionContext().getLong("importId"));
        assertEquals(7, first.getExecutionContext().getLong("publishedVersionId"));
        assertEquals("category=1 food=1 nutrient=2 foodNutrition=2", first.getExecutionContext().getString("counts"));
        assertEquals("version_id,category_code,category_name\n7,01,分類\n", csv("food_category"));
        assertEquals("version_id,food_no,index_no,category_code,food_name,cooking_state,base_weight_g,refuse_rate,remarks\n"
                + "7,01039,0001-1,01,\"食品,Ａ\",,100.00,0,\"注記\n\"\"引用\"\"\"\n", csv("food"));
        assertTrue(csv("nutrient").contains("7,FIB-,食物繊維,g,1,1\n"));
        assertEquals("version_id,food_no,nutrient_code,amount,value_status,raw_value,note_mark,energy_used\n"
                + "7,01039,FIB-,1.3000,ESTIMATED,(1.3),,false\n7,01039,FE,,TRACE,Tr,*,false\n", csv("food_nutrition"));
        clearInvocations(files);
        assertEquals("VERIFIED", run(files, true).getExecutionContext().getString("status"));
        verify(files, never()).write(anyString(), any(), any());
    }

    /**
     * 同じ配置日の4キーを再利用し、内容の異なる CSV だけを条件付きで上書きする。
     *
     * @throws Exception
     *     試験用の転送に失敗した場合
     */
    @Test
    void overwritesOnlyChangedCsv() throws Exception {
        String key = PREFIX + "food.csv.gz";
        byte[] previous = "previous".getBytes(StandardCharsets.UTF_8);
        var files = spy(FoodTableFixture.exportFiles(objects));
        run(files, false);
        objects.put(key, previous);
        clearInvocations(files);
        assertEquals("EXPORTED", run(files, true).getExecutionContext().getString("status"));
        verify(files).write(eq(key), any(), eq(FoodTableParser.digest(previous)));
        verify(files, times(1)).write(anyString(), any(), any());
        verify(files, times(4)).revision(anyString());
        assertTrue(csv("food").contains("01039"));
        assertEquals(4, objects.size());
    }

    /**
     * 照合失敗時は完了とせず、再送時は一致分を維持して不一致分と不足分だけを転送する。
     *
     * @throws Exception
     *     保存先の検査ができない場合
     */
    @Test
    void repairsOnlyIncompleteTransfer() throws Exception {
        var files = spy(FoodTableFixture.exportFiles(objects));
        String key = PREFIX + "food.csv.gz";
        doReturn(false).when(files).matches(eq(key), any());
        assertThrows(IllegalStateException.class, () -> run(files, false));
        assertEquals(Set.of(PREFIX + "food_category.csv.gz", key), objects.keySet());
        byte[] partial = "partial".getBytes(StandardCharsets.UTF_8);
        objects.put(key, partial);
        var retry = spy(FoodTableFixture.exportFiles(objects));
        run(retry, true);
        verify(retry, never()).write(endsWith("/food_category.csv.gz"), any(), any());
        verify(retry).write(eq(key), any(), eq(FoodTableParser.digest(partial)));
        verify(retry).write(endsWith("/nutrient.csv.gz"), any(), isNull());
        verify(retry).write(endsWith("/food_nutrition.csv.gz"), any(), isNull());
        assertTrue(csv("food").contains("01039"));
    }

    /**
     * 一覧取得が拒否された場合には未作成として書き込まない。
     *
     * @throws Exception
     *     モックの設定に失敗した場合
     */
    @Test
    void stopsBeforeUploadWhenListingIsDenied() throws Exception {
        var s3 = mock(AwsS3Component.class);
        when(s3.findObjectETag(PREFIX + "food_category.csv.gz")).thenThrow(new SystemException(new IOException("denied")));
        assertThrows(IllegalStateException.class, () -> run(new NutritionExportFiles(s3), false));
        verify(s3, never()).putObjectConditionally(anyString(), any(), anyString(), any());
    }

    /**
     * 共通部品で現行版を照合し、新規作成と修復で異なる書込条件を渡す。
     *
     * @throws Exception
     *     照合または書込に失敗した場合
     */
    @Test
    void confinesS3AccessAndChecksContents() throws Exception {
        var s3 = mock(AwsS3Component.class);
        var files = new NutritionExportFiles(s3);
        String key = PREFIX + "food.csv.gz";
        var denied = new SystemException(new IOException("denied"));
        when(s3.findObjectETag(key)).thenReturn(null, "tag").thenThrow(denied);
        assertNull(files.revision(key));
        assertEquals("tag", files.revision(key));
        assertSame(denied, assertThrows(IOException.class, () -> files.revision(key)).getCause());
        byte[] contents = { 1, 2 };
        files.write(key, contents, "tag");
        files.write(PREFIX + "food_category.csv.gz", contents, null);
        verify(s3).putObjectConditionally(key, contents, "application/gzip", "tag");
        verify(s3).putObjectConditionally(PREFIX + "food_category.csv.gz", contents, "application/gzip", null);
        when(s3.matchesObject(key, contents)).thenReturn(true, false).thenThrow(denied);
        assertTrue(files.matches(key, contents));
        assertFalse(files.matches(key, contents));
        assertSame(denied, assertThrows(IOException.class, () -> files.matches(key, contents)).getCause());
        doThrow(denied).when(s3).putObjectConditionally(key, contents, "application/gzip", "tag");
        assertSame(denied, assertThrows(IOException.class, () -> files.write(key, contents, "tag")).getCause());
    }

    /** 起動元に終了値を返すため、出力の未完了を例外として伝える。 */
    @Test
    void reportsFailureToLauncher() {
        var execution = new JobExecution(1L, new JobInstance(1L, NUTRITION_EXPORT_JOB_NAME), parameters().toJobParameters());
        execution.setStatus(BatchStatus.FAILED);
        assertThrows(IllegalStateException.class, () -> config.verifyExportExit(new JobExecutionEvent(execution)));
        execution.setStatus(BatchStatus.COMPLETED);
        config.verifyExportExit(new JobExecutionEvent(execution));
    }

    /**
     * 版と配置日を履歴から取得する。
     *
     * @return 再送用の引数
     */
    private JobParametersBuilder parameters() {
        return new JobParametersBuilder().addString("run.id", "run-1").addString("importId", "41");
    }

    /**
     * 引渡しの両項目を指定する。
     *
     * @return 自動起動用の引数
     */
    private JobParametersBuilder automatic() {
        return parameters().addString("publishedVersionId", "7").addString("targetDate", "20261222");
    }

    /**
     * 架空のマスタを抽出し、指定された出力先でステップを実行する。
     *
     * @param files
     *     検査先
     * @param resend
     *     単独起動の場合は true
     * @return 実行結果
     */
    private JobExecution run(NutritionExportFiles files, boolean resend) {
        var version = new FoodVersionInfo(7L, 41L, "版", "2023-04", DAY, null, 1, "出典", "url", "layout",
                null, 1, "PUBLISHED", DAY.atStartOfDay());
        var rows = new FoodChunk(List.of(new FoodCategoryMt(7L, "01", "分類")),
                List.of(new NutrientMt(7L, "FIB-", "食物繊維", "g", 1, 1), new NutrientMt(7L, "FE", "鉄", "mg", 2, 2)),
                List.of(new FoodMt(7L, "01039", "01", "0001-1", "食品,Ａ", "非出力", null,
                        new BigDecimal("100.00"), 0, "注記\n\"引用\"")),
                List.of(new FoodNutritionMt(7L, "01039", "FIB-", new BigDecimal("1.3000"), "(1.3)", "ESTIMATED", null, false),
                        new FoodNutritionMt(7L, "01039", "FE", null, "Tr", "TRACE", "*", false)));
        var service = mock(FoodExportService.class);
        when(service.load(41L, resend ? null : 7L, resend ? null : DAY))
                .thenReturn(new FoodExport(DAY, "sha", version, rows));
        var execution = new JobExecution(1L, new JobInstance(1L, NUTRITION_EXPORT_JOB_NAME),
                (resend ? parameters() : automatic()).toJobParameters());
        var step = new StepExecution(NUTRITION_EXPORT_STEP_NAME, execution);
        new NutritionExportTasklet(service, files).execute(step.createStepContribution(),
                new ChunkContext(new StepContext(step)));
        return execution;
    }

    /**
     * CSV を圧縮前の文字列に戻す。
     *
     * @param name
     *     ファイル名の本体
     * @return BOM・改行を含む出力内容
     * @throws IOException
     *     ファイルを展開できない場合
     */
    private String csv(String name) throws IOException {
        try (var gzip = new GZIPInputStream(new ByteArrayInputStream(objects.get(PREFIX + name + ".csv.gz")))) {
            return new String(gzip.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
