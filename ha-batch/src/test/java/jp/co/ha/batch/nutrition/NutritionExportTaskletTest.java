package jp.co.ha.batch.nutrition;

import static jp.co.ha.batch.base.BatchConfigConst.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.zip.GZIPInputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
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
import jp.co.ha.common.aws.AwsProperties;
import jp.co.ha.db.dto.FoodVersionInfo;
import jp.co.ha.db.entity.FoodCategoryMt;
import jp.co.ha.db.entity.FoodMt;
import jp.co.ha.db.entity.FoodNutritionMt;
import jp.co.ha.db.entity.NutrientMt;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.model.S3Object;
import tools.jackson.databind.json.JsonMapper;

/**
 * 食品マスタの列と転送結果、未完了の修復、完了済みの上書き防止を検証する。
 *
 * @version 1.0.0
 */
public class NutritionExportTaskletTest {

    /** 作成日や現在日とは独立した原本の配置日 */
    private static final LocalDate DAY = LocalDate.of(2026, 12, 22);
    /** 配置日・版・取込 ID ごとの固定キー */
    private static final String PREFIX = "analysis/20261222/foods/7/41/";
    /** 書き込みを許す一時出力先 */
    @TempDir
    Path root;
    /** 実際の起動設定 */
    private final NutritionExportConfig config = new NutritionExportConfig();
    /** 完了ファイルの変換 */
    private final JsonMapper json = JsonMapper.builder().build();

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
     * 記号・先頭ゼロ・改行・引用符・NULL と、原表の注記と出典を照合する。
     *
     * @throws IOException
     *     検査ファイルが読み取れない場合
     */
    @Test
    void publishesOnlyMasterColumnsAndVerifiesResend() throws IOException {
        var files = spy(config.localNutritionExport(root.toString()));
        var first = run(files, false);
        assertEquals("EXPORTED", first.getExecutionContext().getString("status"));
        var directory = root.resolve(PREFIX);
        var marker = directory.resolve("_SUCCESS.json");
        var manifest = json.readTree(Files.readAllBytes(marker));
        assertEquals(41, manifest.get("importId").asInt());
        assertEquals(7, manifest.get("publishedVersionId").asInt());
        assertEquals("20261222", manifest.get("targetDate").asString());
        assertEquals("出典", manifest.get("citation").asString());
        assertEquals(4, manifest.get("files").size());
        assertEquals("version_id,category_code,category_name\n7,01,分類\n", csv("food_category"));
        assertEquals("version_id,food_no,index_no,category_code,food_name,cooking_state,base_weight_g,refuse_rate,remarks\n"
                + "7,01039,0001-1,01,\"食品,Ａ\",,100.00,0,\"注記\n\"\"引用\"\"\"\n", csv("food"));
        assertTrue(csv("nutrient").contains("7,FIB-,食物繊維,g,1,1\n"));
        assertEquals("version_id,food_no,nutrient_code,amount,value_status,raw_value,note_mark,energy_used\n"
                + "7,01039,FIB-,1.3000,ESTIMATED,(1.3),,false\n7,01039,FE,,TRACE,Tr,*,false\n", csv("food_nutrition"));
        clearInvocations(files);
        assertEquals("VERIFIED", run(files, true).getExecutionContext().getString("status"));
        Files.writeString(marker, "{}");
        assertThrows(IllegalStateException.class, () -> run(files, true));
        assertEquals("{}", Files.readString(marker));
        Files.writeString(directory.resolve("food.csv.gz"), "unexpected");
        assertThrows(IllegalStateException.class, () -> run(files, true));
        verify(files, never()).write(anyString(), any(), any());
    }

    /**
     * 照合失敗時は完了とせず、再送時は一致分を維持して不一致分と不足分だけを転送する。
     *
     * @throws IOException
     *     一時領域の検査ができない場合
     */
    @Test
    void repairsOnlyIncompleteTransfer() throws IOException {
        var files = spy(new NutritionExportFiles.Local(root));
        String key = PREFIX + "food.csv.gz";
        doReturn(false).when(files).matches(eq(key), any());
        assertThrows(IllegalStateException.class, () -> run(files, false));
        assertFalse(Files.exists(root.resolve(PREFIX + "_SUCCESS.json")));
        Files.writeString(root.resolve(key), "partial");
        var retry = spy(new NutritionExportFiles.Local(root));
        run(retry, true);
        verify(retry, never()).write(endsWith("/food_category.csv.gz"), any(), any());
        verify(retry).write(eq(key), any(), eq("local"));
        verify(retry).write(endsWith("/_SUCCESS.json"), any(), isNull());
        assertTrue(csv("food").contains("01039"));
    }

    /** 保存先の外部やディレクトリは未作成ファイルとして扱わない。 */
    @Test
    void rejectsUnexpectedLocalPaths() {
        var files = new NutritionExportFiles.Local(root);
        assertThrows(IOException.class, () -> files.revision("../outside"));
        assertThrows(IOException.class, () -> files.revision("."));
    }

    /**
     * S3 の欠落・別キー・拒否、条件付き書込とサイズ・内容の照合を確認する。
     *
     * @throws IOException
     *     代替ストリームが読めない場合
     */
    @Test
    void confinesS3AccessAndChecksContents() throws IOException {
        var client = mock(S3Client.class);
        var aws = mock(AwsProperties.class);
        when(aws.backet()).thenReturn("allowed");
        var files = config.s3NutritionExport(client, aws);
        String key = PREFIX + "food.csv.gz";
        var list = ListObjectsV2Request.builder().bucket("allowed").prefix(key).maxKeys(1).build();
        when(client.listObjectsV2(list))
                .thenReturn(ListObjectsV2Response.builder().contents(S3Object.builder().key(key + ".tmp").build()).build())
                .thenReturn(ListObjectsV2Response.builder().contents(S3Object.builder().key(key).eTag("tag").build()).build())
                .thenThrow(S3Exception.builder().statusCode(403).build());
        assertNull(files.revision(key));
        assertEquals("tag", files.revision(key));
        assertThrows(S3Exception.class, () -> files.revision(key));
        byte[] contents = { 1, 2 };
        files.write(key, contents, "tag");
        files.write(PREFIX + "_SUCCESS.json", contents, null);
        verify(client).putObject(eq(PutObjectRequest.builder().bucket("allowed").key(key).ifMatch("tag")
                .contentType("application/gzip").build()), any(RequestBody.class));
        verify(client).putObject(eq(PutObjectRequest.builder().bucket("allowed").key(PREFIX + "_SUCCESS.json")
                .ifNoneMatch("*").contentType("application/json").build()), any(RequestBody.class));
        var get = GetObjectRequest.builder().bucket("allowed").key(key).build();
        when(client.getObject(get)).thenAnswer(call -> new ResponseInputStream<>(
                GetObjectResponse.builder().contentLength(2L).build(), new ByteArrayInputStream(contents)));
        assertTrue(files.matches(key, contents));
        assertFalse(files.matches(key, new byte[] { 1, 3 }));
        assertFalse(files.matches(key, new byte[3]));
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
        when(service.load(41L, resend ? null : 7L, resend ? null : DAY)).thenReturn(new FoodExport(DAY, "sha", version, rows));
        var execution = new JobExecution(1L, new JobInstance(1L, NUTRITION_EXPORT_JOB_NAME),
                (resend ? parameters() : automatic()).toJobParameters());
        var step = new StepExecution(NUTRITION_EXPORT_STEP_NAME, execution);
        new NutritionExportTasklet(service, files, json).execute(step.createStepContribution(),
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
        try (var gzip = new GZIPInputStream(Files.newInputStream(root.resolve(PREFIX + name + ".csv.gz")))) {
            return new String(gzip.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
