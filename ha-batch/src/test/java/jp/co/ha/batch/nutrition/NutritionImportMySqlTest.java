package jp.co.ha.batch.nutrition;

import static jp.co.ha.batch.nutrition.FoodTableFixture.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.zip.GZIPInputStream;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.infrastructure.item.ExecutionContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.testcontainers.mysql.MySQLContainer;

import jp.co.ha.batch.Application;
import jp.co.ha.batch.analysis.DailyNutritionFiles;
import jp.co.ha.batch.analysis.DailyNutritionFixture;
import jp.co.ha.batch.base.DailyJobParametersValidator;
import jp.co.ha.batch.base.NutritionImportJobParametersValidator;
import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.food.dto.FoodImportCheck;
import jp.co.ha.business.food.dto.MealRecord.Input;
import jp.co.ha.business.food.dto.MealRecord.Selection;
import jp.co.ha.business.food.service.FoodExportService;
import jp.co.ha.business.food.service.FoodImportService;
import jp.co.ha.business.food.service.FoodReferenceService;
import jp.co.ha.business.food.service.MealService;
import jp.co.ha.common.aws.AwsProperties;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.system.SystemProperties;
import jp.co.ha.db.dto.FoodImportResult;

/**
 * 合成した本表を実際のジョブで専用 MySQL に取り込み、履歴・現在の食品マスタ・受渡しを照合する。
 *
 * @version 1.0.0
 */
@Tag("integration")
@SpringBootTest(classes = Application.class, webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.batch.job.name=nutritionImportBatchJob", "spring.batch.job.enabled=false", "spring.flyway.enabled=true",
        "logging.level.jp.co.ha.db.mapper=WARN",
        "ha-batch.daily-health-info-analysis.temp-dir-path=target/daily/health",
        "ha-batch.daily-user-analysis.temp-dir-path=target/daily/user",
        "ha-batch.daily-api-log-analysis.temp-dir-path=target/daily/api",
        "ha-batch.daily-batch-log-analysis.temp-dir-path=target/daily/batch" })
@ActiveProfiles("local")
public class NutritionImportMySqlTest {

    /** 開発 DB と分離した検証用 MySQL */
    private static final MySQLContainer mysql = new MySQLContainer("mysql:9.7.4.1-work3g.1");
    /** local の共通バケット設定 */
    @Autowired
    private AwsProperties aws;
    /** 認証方式と同じ環境設定 */
    @Autowired
    private SystemProperties system;
    /** 実行履歴を管理する起動元 */
    @Autowired
    private JobOperator operator;
    /** 起動とステップの管理表 */
    @Autowired
    private JobRepository repository;
    /** ステップの取引管理 */
    @Autowired
    private PlatformTransactionManager manager;
    /** 本番と同じ履歴・洗い替え処理 */
    @Autowired
    private FoodImportService importService;
    /** 取込履歴をロックして4表を抽出する処理 */
    @Autowired
    private FoodExportService exportService;
    /** 実際の5ジョブを含む日次構成 */
    @Autowired
    @Qualifier("dailyAnalysisJobSet")
    private Job dailyJobSet;
    /** 日次の出力先を試験内だけに限定する */
    @MockitoBean
    private AwsS3Component s3;
    /** 個別ジョブの外部通知を試験内で受ける */
    @MockitoBean
    private SlackApiComponent slack;
    /** 洗い替えをまたぐ食事履歴の確認 */
    @Autowired
    private MealService mealService;
    /** 食品選択の照合 */
    @Autowired
    private FoodReferenceService foodReferenceService;
    /** 確定後の状態を検査する独立した接続 */
    @Autowired
    private JdbcTemplate jdbc;

    /**
     * マイグレーションとアプリケーションを専用 DB に接続する。
     *
     * @param registry
     *     テスト専用プロパティ
     */
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        mysql.start();
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
    }

    /** 専用 DB を終了する。 */
    @AfterAll
    static void stopDatabase() {
        mysql.stop();
    }

    /**
     * 同一内容、訂正途中の障害、再試行、並行実行と転送時の障害を順に再現する。
     *
     * @throws Exception
     *     合成ブックまたはジョブを準備できない場合
     */
    @Test
    void replacesOnlyWithCompleteFiles() throws Exception {
        var emptyFiles = mock(DailyNutritionFiles.class);
        export("20261222", "no-publication", emptyFiles, BatchStatus.FAILED);
        verifyNoInteractions(emptyFiles);
        byte[] original = book(sheet -> cell(sheet, "G13").setCellValue("95"));
        var unapproved = run("unapproved", new byte[] { 1, 2 }, 0);
        assertEquals("FAILED", unapproved.importStatus());
        var first = run("scheduled", original, 1, "2026-12-20T16:00:00Z");
        assertNull(first.retryOf());
        assertEquals(unapproved.objectKey(), first.objectKey());
        assertNotEquals(unapproved.sha256(), first.sha256());
        assertEquals(FoodTableParser.digest(original), first.sha256());
        assertEquals("SUCCESS", first.importStatus());
        assertEquals(2, first.readCount());
        assertEquals(2, first.insertCount());
        assertEquals(12, first.excludedCount());
        assertEquals(0, first.errorCount());
        assertEquals(106, details());
        assertCurrent(95);
        verifyDailyOutputs();
        jdbc.update("""
                INSERT INTO DASHBOARD_USER_INFO (SEQ_USER_ID, PASSWORD, MAIL_ADDRESS, PASSWORD_EXPIRE,
                    REG_DATE, UPDATE_DATE)
                VALUES (7, UUID(), 'meal@example.invalid', '2099-01-01', NOW(), NOW())
                """);
        var input = new Input(LocalDate.of(2026, 12, 22), "LUNCH", null,
                List.of(new Selection(null, "01001",
                        foodReferenceService.findCurrent("01001").orElseThrow().food().selectionHash(),
                        BigDecimal.valueOf(150))));
        var saved = mealService.detail(7, mealService.create(7, input).mealId());
        assertEquals("143 kcal", saved.totals().stream().filter(t -> "ENERC_KCAL".equals(t.code()))
                .findFirst().orElseThrow().display());

        var objects = new ConcurrentHashMap<String, byte[]>();
        String daily = "analysis/20261222/health_info.csv.gz";
        objects.put(daily, "daily".getBytes(StandardCharsets.UTF_8));
        var destination = DailyNutritionFixture.exportFiles(objects);
        var interrupted = spy(destination);
        doThrow(new IOException("中断")).when(interrupted).write(endsWith("nutrient.csv.gz"), any(), isNull());
        var failed = export("20261222", "partial", interrupted, BatchStatus.FAILED);
        assertEquals("FAILED", failed.getString("status"));
        String prefix = failed.getString("prefix");
        assertEquals("analysis/20261222/", prefix);
        assertTrue(objects.containsKey(prefix + "food.csv.gz"));
        assertFalse(objects.containsKey(prefix + "nutrient.csv.gz"));
        assertEquals(3, objects.size());
        assertCurrent(95);

        var repeated = run("scheduled", original, 1, "2026-12-21T16:00:00Z");
        assertNotEquals(first.requestId(), repeated.requestId());
        assertEquals("SUCCESS", repeated.importStatus());
        assertNotEquals(first.importId(), repeated.importId());
        assertEquals(first.sha256(), repeated.sha256());
        assertEquals(first.objectKey(), repeated.objectKey());
        assertEquals(2, repeated.readCount());
        assertEquals(2, repeated.insertCount());
        assertEquals(106, details());
        assertCurrent(95);
        assertEquals("SUCCESS", importService.findResult(first.importId()).importStatus());
        var archived = mealService.detail(7, saved.mealId());
        assertEquals(saved.items(), archived.items());
        assertEquals(saved.totals(), archived.totals());
        assertEquals(saved.sources(), archived.sources());

        byte[] correction = book(sheet -> cell(sheet, "G13").setCellValue("96"));
        // 現在の95は許可し、新原本の96だけを登録時に拒否する。
        jdbc.execute("ALTER TABLE FOOD_NUTRITION_MT ADD CONSTRAINT TEST_PARTIAL "
                + "CHECK (FOOD_NO <> '01001' OR NUTRIENT_CODE <> 'ENERC_KCAL' OR AMOUNT <> 96)");
        var partial = run("partial", correction, 2);
        assertEquals("REPLACE", partial.errorLocation());
        assertEquals("FAILED", partial.importStatus());
        assertEquals(2, partial.readCount());
        jdbc.execute("ALTER TABLE FOOD_NUTRITION_MT DROP CHECK TEST_PARTIAL");
        assertCurrent(95);

        jdbc.execute("""
                ALTER TABLE FOOD_IMPORT_HISTORY ADD CONSTRAINT TEST_FINISH
                CHECK (CORRECTION_NO <> 2 OR IMPORT_STATUS <> 'SUCCESS')
                """);
        var rejected = run("before-publish", correction, 2);
        jdbc.execute("ALTER TABLE FOOD_IMPORT_HISTORY DROP CHECK TEST_FINISH");
        assertEquals("REPLACE", rejected.errorLocation());
        assertEquals("FAILED", rejected.importStatus());
        assertEquals(106, details());
        assertCurrent(95);
        assertEquals(archived, mealService.detail(7, saved.mealId()));

        var layout = run("wrong-unit", book(sheet -> cell(sheet, "H11").setCellValue("mg")), 2);
        assertEquals("FAILED", layout.importStatus());
        assertTrue(layout.errorLocation().startsWith("表全体!H11"));
        assertCurrent(95);
        assertEquals(archived, mealService.detail(7, saved.mealId()));

        // 再取込版の4表を揃えてから同日の別取込で上書きする。途中失敗した場合は再送する。
        String details = prefix + "food_nutrition.csv.gz";
        var resumed = export("20261222", "resend", destination, BatchStatus.COMPLETED);
        assertFalse(resumed.containsKey("publishedVersionId"));
        assertEquals("EXPORTED", resumed.getString("status"));
        assertEquals("category=1 food=2 nutrient=53 foodNutrition=106", resumed.getString("counts"));
        assertEquals(prefix, resumed.getString("prefix"));
        assertTrue(detailsCsv(objects.get(details)).contains("01001,ENERC_KCAL,95.0000,VALUE,95,"));
        var previous = Map.copyOf(objects);
        assertEquals(5, previous.size());
        var retry = run("retry", correction, 2);
        assertEquals("SUCCESS", retry.importStatus());
        assertNull(retry.retryOf());
        assertNotEquals(rejected.importId(), retry.importId());
        assertEquals(2, retry.insertCount());
        assertEquals(106, details());
        assertEquals("SUCCESS", importService.findResult(first.importId()).importStatus());
        var failure = spy(destination);
        doThrow(new IOException("中断")).when(failure).write(eq(details), any(), anyString());
        export("20261222", "interrupted", failure, BatchStatus.FAILED);
        assertArrayEquals(previous.get(details), objects.get(details));
        assertEquals(5, objects.size());
        var current = export("20261222", "current", destination, BatchStatus.COMPLETED);
        assertEquals("EXPORTED", current.getString("status"));
        assertEquals(prefix, current.getString("prefix"));
        assertFalse(current.containsKey("importId"));
        var updated = Map.copyOf(objects);
        assertEquals(previous.keySet(), updated.keySet());
        assertTrue(detailsCsv(objects.get(details)).contains("01001,ENERC_KCAL,96.0000,VALUE,96,"));
        assertEquals("daily", new String(objects.get(daily), StandardCharsets.UTF_8));
        assertEquals(5, objects.size());
        assertEquals("VERIFIED", export("20261222", "verify-retry", destination, BatchStatus.COMPLETED).getString("status"));
        assertCurrent(96);
        var history = mealService.detail(7, saved.mealId());
        assertEquals(saved.items(), history.items());
        assertEquals(saved.totals(), history.totals());
        assertEquals(saved.sources(), history.sources());
        assertEquals("144 kcal", mealService.reuse(7, saved.mealId(), input.date(), "DINNER")
                .items().getFirst().nutrients().stream().filter(n -> "ENERC_KCAL".equals(n.code()))
                .findFirst().orElseThrow().display());
        assertArrayEquals(updated.get(details), objects.get(details));

        // 翌日の先頭ファイル転送中に現在の食品マスタを切り替えても、全ファイルが抽出時の版に揃う。
        byte[] next = book(sheet -> cell(sheet, "B14").setCellValue("01003"));
        var switching = spy(destination);
        try (var executor = Executors.newFixedThreadPool(2)) {
            doAnswer(invocation -> {
                executor.submit(() -> {
                    var changed = run("changed", next, 3);
                    assertEquals(2, changed.insertCount());
                    assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM FOOD_MT WHERE FOOD_NO = '01002'",
                            Integer.class));
                    return changed.importId();
                }).get(60, TimeUnit.SECONDS);
                return invocation.callRealMethod();
            }).when(switching).write(eq("analysis/20261223/food_category.csv.gz"), any(), isNull());
            var tomorrow = export("20261223", "tomorrow", switching, BatchStatus.COMPLETED);
            assertEquals("EXPORTED", tomorrow.getString("status"));
            assertEquals(9, objects.size());
            for (var entry : updated.entrySet()) {
                if (!entry.getKey().equals(daily)) {
                    assertArrayEquals(entry.getValue(), objects.get(entry.getKey().replace("20261222", "20261223")));
                }
            }
            var barrier = new CyclicBarrier(2);
            var transfers = List.of("automatic", "manual").stream().map(name -> executor.submit(() -> {
                barrier.await(20, TimeUnit.SECONDS);
                return export("20261223", name, destination, BatchStatus.COMPLETED);
            })).toList();
            var automatic = transfers.getFirst().get(60, TimeUnit.SECONDS);
            var manual = transfers.getLast().get(60, TimeUnit.SECONDS);
            assertEquals(automatic.getString("counts"), manual.getString("counts"));
            assertEquals(List.of("EXPORTED", "VERIFIED"),
                    List.of(automatic.getString("status"), manual.getString("status")).stream().sorted().toList());
            var foods = detailsCsv(objects.get("analysis/20261223/food.csv.gz"));
            assertTrue(foods.contains("01003"));
            assertFalse(foods.contains("01002"));
            assertArrayEquals(updated.get(details), objects.get(details));
        }

        var handoff = run("scheduled", book(sheet -> cell(sheet, "D13").setCellValue("訂正食品")), 4,
                "2026-12-22T16:00:00Z");
        assertEquals("SUCCESS", handoff.importStatus());
        assertEquals("EXPORTED", export("20261222", "resend-handoff", destination, BatchStatus.COMPLETED)
                .getString("status"));
        assertEquals("SUCCESS", run("restore", original, 1).importStatus());
        assertCurrent(95);
        assertEquals(saved, mealService.detail(7, saved.mealId()));
    }

    /**
     * 食品0件、値の異常と未承認の内容は区別して記録し、マスタに反映しない。
     *
     * @throws Exception
     *     原本準備またはジョブ起動に失敗した場合
     */
    @Test
    void recordsFileAndRowFailures() throws Exception {
        var empty = run("empty", book(sheet -> {
            sheet.removeRow(sheet.getRow(13));
            sheet.removeRow(sheet.getRow(12));
        }), 10);
        assertEquals(0, empty.readCount());
        assertEquals(0, empty.errorCount());
        assertTrue(empty.errorLocation().contains("食品件数"));
        var bad = run("invalid", book(sheet -> cell(sheet, "G13").setCellValue("未知の値")), 10);
        assertEquals(1, bad.errorCount());
        assertEquals(2, bad.readCount());
        assertTrue(bad.errorLocation().startsWith("表全体!G13"));
        assertFalse(bad.errorReason().contains("未知の値"));
        assertEquals("FAILED", bad.importStatus());
        var unknown = run("unknown", new byte[] { 1, 2, 3 }, 0);
        assertEquals("SHA-256", unknown.errorLocation());
        assertNotNull(unknown.sha256());
        assertEquals("FAILED", unknown.importStatus());
    }

    /**
     * 定時実行で固定キーが未配置なら取込 ID を採番せず、異常終了する。
     *
     * @throws Exception
     *     試験ジョブの準備・実行に失敗した場合
     */
    @Test
    void failsScheduledRunWithoutInput() throws Exception {
        var parameters = new JobParametersBuilder().addString("run.id", "scheduled")
                .addString("scheduledTime", "2026-12-23T16:00:00Z").toJobParameters();
        var before = jdbc.queryForList("SELECT * FROM FOOD_MT ORDER BY FOOD_NO");
        var execution = operator.start(job("main.xlsx", null, 0, true), parameters);
        assertEquals(before, jdbc.queryForList("SELECT * FROM FOOD_MT ORDER BY FOOD_NO"));
        assertEquals(BatchStatus.FAILED, execution.getStatus());
        assertTrue(execution.getAllFailureExceptions().stream()
                .anyMatch(e -> e.getMessage().contains("status=NO_INPUT")));
        assertEquals("NO_INPUT", execution.getExecutionContext().getString("status"));
        assertFalse(execution.getExecutionContext().containsKey("importId"));
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM FOOD_IMPORT_HISTORY WHERE JOB_EXECUTION_ID = ?", Integer.class, execution.getId()));
    }

    /**
     * 原本未配置日の一括実行で既存4ジョブと食品4表の出力先、順番、内容を確認する。
     *
     * @throws Exception
     *     ジョブ実行またはファイル読取に失敗した場合
     */
    private void verifyDailyOutputs() throws Exception {
        var files = new java.util.LinkedHashMap<String, byte[]>();
        doAnswer(call -> {
            files.put(call.getArgument(0), Files.readAllBytes(call.getArgument(1, File.class).toPath()));
            return null;
        }).when(s3).putFile(anyString(), any(File.class));
        doAnswer(call -> {
            files.put(call.getArgument(0), call.getArgument(1));
            return null;
        }).when(s3).putObjectConditionally(anyString(), any(), eq("application/gzip"), isNull());
        when(s3.matchesObject(anyString(), any())).thenAnswer(call ->
                java.util.Arrays.equals(files.get(call.getArgument(0)), call.getArgument(1, byte[].class)));
        var params = new JobParametersBuilder().addString("d", "20261223").addString("run.id", "day").toJobParameters();
        var result = operator.start(dailyJobSet, params);
        assertEquals(BatchStatus.COMPLETED, result.getStatus());
        String prefix = "analysis/20261223/";
        var names = List.of("health_info", "user", "api_log", "batch_log", "food_category", "food", "nutrient",
                "food_nutrition");
        assertEquals(names.stream().map(name -> prefix + name + ".csv.gz").toList(), List.copyOf(files.keySet()));
        for (String name : names.subList(4, 8)) {
            var csv = detailsCsv(files.get(prefix + name + ".csv.gz"));
            assertFalse(csv.lines().findFirst().orElseThrow().contains("version_id"));
            assertTrue(csv.lines().count() > 1);
        }
        verify(slack, times(4)).sendFile(any(), any(File.class), anyString());
    }

    /**
     * 処理対象日だけを出力ジョブに渡し、実行履歴と結果を照合する。
     *
     * @param date
     *     出力対象日
     * @param run
     *     出力の起動識別子
     * @param files
     *     保存先
     * @param status
     *     期待する結果
     * @return 出力ジョブの記録
     * @throws Exception
     *     ジョブ起動に失敗した場合
     */
    private ExecutionContext export(String date, String run, DailyNutritionFiles files, BatchStatus status)
            throws Exception {
        var builder = new JobParametersBuilder().addString("run.id", run).addString("d", date);
        var job = DailyNutritionFixture.job(repository, manager, exportService, files,
                new DailyJobParametersValidator(system, aws));
        var execution = operator.start(job, builder.toJobParameters());
        assertEquals("dailyNutritionJob", execution.getJobInstance().getJobName());
        assertEquals("dailyNutritionStep", execution.getStepExecutions().iterator().next().getStepName());
        assertEquals(status, execution.getStatus());
        assertEquals(status.name(), jdbc.queryForObject(
                "SELECT STATUS FROM BATCH_JOB_EXECUTION WHERE JOB_EXECUTION_ID = ?", String.class, execution.getId()));
        return execution.getExecutionContext();
    }

    /**
     * 同日訂正した成分値の混在を検査する。
     *
     * @param content
     *     対象日の圧縮ファイル
     * @return 食品別成分の展開結果
     * @throws IOException
     *     読取に失敗した場合
     */
    private String detailsCsv(byte[] content) throws IOException {
        try (var stream = new GZIPInputStream(new ByteArrayInputStream(content))) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /**
     * 実際の起動パラメータを作り、ステップ終了後の実行情報と MySQL の両方を検査する。
     *
     * @param request
     *     実行識別子
     * @param bytes
     *     今回の入力
     * @param correction
     *     合成ブックの訂正順。0なら承認しない
     * @return 確定後の業務履歴
     * @throws Exception
     *     入力準備またはジョブ起動に失敗した場合
     */
    private FoodImportResult run(String request, byte[] bytes, int correction) throws Exception {
        return run(request, bytes, correction, null);
    }

    /**
     * @param runId
     *     手動実行識別子または scheduled
     * @param bytes
     *     合成原本
     * @param correction
     *     訂正順
     * @param time
     *     定期実行の予定時刻。手動なら未指定
     * @return 取込履歴
     * @throws Exception
     *     試験ジョブの起動に失敗した場合
     */
    private FoodImportResult run(String runId, byte[] bytes, int correction, String time) throws Exception {
        String file = "main.xlsx";
        String key = "foods/import/" + file;
        var builder = new JobParametersBuilder().addString("run.id", runId);
        if (time != null) {
            builder.addString("scheduledTime", time);
        }
        var execution = operator.start(job(file, bytes, correction, time != null), builder.toJobParameters());
        assertEquals(1, execution.getStepExecutions().size());
        long id = execution.getExecutionContext().getLong("importId");
        var result = importService.findResult(id);
        assertEquals(4, UUID.fromString(result.requestId()).version());
        assertEquals(aws.backet(), result.bucketName());
        assertEquals(key, result.objectKey());
        assertNull(result.eventId());
        assertEquals(file, result.fileName());
        assertEquals(execution.getId(), result.jobExecutionId());
        assertNull(execution.getJobParameters().getString("d"));
        assertNotNull(result.endedAt());
        boolean failed = "FAILED".equals(result.importStatus());
        assertEquals(failed ? BatchStatus.FAILED : BatchStatus.COMPLETED, execution.getStatus());
        assertEquals(execution.getStatus().name(), jdbc.queryForObject(
                "SELECT STATUS FROM BATCH_JOB_EXECUTION WHERE JOB_EXECUTION_ID = ?", String.class, execution.getId()));
        assertEquals(result.importStatus(), execution.getExecutionContext().getString("status"));
        assertFalse(execution.getExecutionContext().containsKey("publishedVersionId"));
        return result;
    }

    /**
     * 入出力先と承認定義を合成試験用に限定し、本番と同じ Job と Step を組み立てる。
     *
     * @param file
     *     固定キーのファイル名
     * @param bytes
     *     合成ブック。未配置は null
     * @param correction
     *     訂正順。0なら未承認
     * @param scheduled
     *     dev の予定時刻から起動する場合は true
     * @return 同期実行するジョブ
     * @throws BaseException
     *     代替応答の準備に失敗した場合
     */
    private Job job(String file, byte[] bytes, int correction, boolean scheduled)
            throws BaseException {
        var config = new NutritionImportConfig();
        var inputS3 = mock(AwsS3Component.class);
        String key = "foods/import/" + file;
        if (bytes != null) {
            when(inputS3.findObjectETag(key)).thenReturn("test-etag");
            when(inputS3.getS3ObjectByKey(key, FoodTableParser.MAX_BYTES)).thenReturn(bytes);
        }
        var revision = new FoodTableRevision(file, correction == 0 ? "0".repeat(64) : FoodTableParser.digest(bytes),
                FoodTableLayout.UPDATED_ON,
                FoodTableLayout.UPDATED_ON, correction,
                new FoodImportCheck(Map.of("01", 2L), FoodTableLayout.EXPECTED.units(), STATUSES),
                "https://example.invalid", "試験用");
        var tasklet = new NutritionImportTasklet(importService, inputS3, aws,
                List.of(revision));
        var step = config.nutritionImportStep(repository, manager, tasklet);
        var settings = scheduled ? new SystemProperties("10", SystemProperties.Environment.DEV) : system;
        return config.nutritionImportBatchJob(repository, step, new NutritionImportJobParametersValidator(settings, aws));
    }

    /**
     * 入替失敗時の行数と成分を確認する。
     *
     * @param energy
     *     期待する熱量
     */
    private void assertCurrent(int energy) {
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM FOOD_MT", Integer.class));
        assertEquals(106, details());
        assertEquals(energy, jdbc.queryForObject("""
                SELECT AMOUNT FROM FOOD_NUTRITION_MT WHERE FOOD_NO = '01001' AND NUTRIENT_CODE = 'ENERC_KCAL'
                """, Integer.class));
    }

    /**
     * 食品別成分を数える。
     *
     * @return 全件数
     */
    private int details() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM FOOD_NUTRITION_MT", Integer.class);
    }
}
