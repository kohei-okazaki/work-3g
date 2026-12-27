package jp.co.ha.batch.nutrition;

import static jp.co.ha.batch.nutrition.FoodTableFixture.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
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
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.mysql.MySQLContainer;

import jp.co.ha.batch.Application;
import jp.co.ha.business.food.dto.FoodImportCheck;
import jp.co.ha.business.food.dto.MealRecord;
import jp.co.ha.business.food.dto.MealRecord.Input;
import jp.co.ha.business.food.dto.MealRecord.Selection;
import jp.co.ha.business.food.service.FoodExportService;
import jp.co.ha.business.food.service.FoodImportService;
import jp.co.ha.business.food.service.MealService;
import jp.co.ha.common.aws.AwsProperties;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.system.SystemProperties;
import jp.co.ha.db.dto.FoodImportResult;

/**
 * 合成した本表を実際のジョブで専用 MySQL に取り込み、履歴・公開版・受渡しを照合する。
 *
 * @version 1.0.0
 */
@Tag("integration")
@SpringBootTest(classes = Application.class, webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.batch.job.name=nutritionImportBatchJob", "spring.batch.job.enabled=false", "spring.flyway.enabled=true",
        "logging.level.jp.co.ha.db.mapper=WARN" })
@ActiveProfiles("local")
public class NutritionImportMySqlTest {

    /** 開発 DB と分離した検証用 MySQL */
    private static final MySQLContainer mysql = new MySQLContainer("mysql:9.7.4");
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
    /** 本番と同じ履歴・公開処理 */
    @Autowired
    private FoodImportService importService;
    /** 取込履歴をロックして成功した版を復元する処理 */
    @Autowired
    private FoodExportService exportService;
    /** 版切替をまたぐ食事履歴の確認 */
    @Autowired
    private MealService mealService;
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
     * 同一内容、訂正途中の障害、再試行、遅着、並行実行と公開後の障害を順に再現する。
     *
     * @throws Exception
     *     合成ブックまたはジョブを準備できない場合
     */
    @Test
    void publishesOnlyCompleteRevisions() throws Exception {
        byte[] original = book(sheet -> cell(sheet, "G13").setCellValue("95"));
        var unapproved = run("unapproved", new byte[] { 1, 2 }, 0, null);
        assertEquals("FAILED", unapproved.importStatus());
        var first = run("first", original, 1, unapproved.importId());
        assertEquals(unapproved.importId(), first.retryOf());
        assertEquals(unapproved.objectKey(), first.objectKey());
        assertNotEquals(unapproved.sha256(), first.sha256());
        assertEquals(FoodTableParser.digest(original), first.sha256());
        assertEquals("PUBLISHED", first.importStatus());
        assertEquals(2, first.readCount());
        assertEquals(2, first.insertCount());
        assertEquals(12, first.excludedCount());
        assertEquals(0, first.errorCount());
        assertEquals(106, details(first.versionId()));
        assertCurrent(first.versionId(), 1);
        jdbc.update("""
                INSERT INTO DASHBOARD_USER_INFO (SEQ_USER_ID, PASSWORD, MAIL_ADDRESS, PASSWORD_EXPIRE,
                    REG_DATE, UPDATE_DATE)
                VALUES (7, UUID(), 'meal@example.invalid', '2099-01-01', NOW(), NOW())
                """);
        var input = new Input(LocalDate.of(2026, 12, 22), "LUNCH", null,
                List.of(new Selection(null, "01001", first.versionId(), BigDecimal.valueOf(150))));
        var saved = mealService.detail(7, mealService.create(7, input).mealId());
        assertEquals("143 kcal", saved.totals().stream().filter(t -> "ENERC_KCAL".equals(t.code()))
                .findFirst().orElseThrow().display());

        var objects = new ConcurrentHashMap<String, byte[]>();
        String daily = "analysis/20261222/healthinfo.csv.gz";
        objects.put(daily, "daily".getBytes(StandardCharsets.UTF_8));
        var destination = exportFiles(objects);
        var interrupted = spy(destination);
        doThrow(new IOException("中断")).when(interrupted).write(endsWith("nutrient.csv.gz"), any(), isNull());
        var failed = export(first, "partial", interrupted, false, BatchStatus.FAILED);
        assertEquals("FAILED", failed.getString("status"));
        String prefix = failed.getString("prefix");
        assertEquals("analysis/20261222/", prefix);
        assertTrue(objects.containsKey(prefix + "food.csv.gz"));
        assertFalse(objects.containsKey(prefix + "nutrient.csv.gz"));
        assertEquals(3, objects.size());
        assertCurrent(first.versionId(), 1);

        var duplicate = run("renamed", original, 1, null);
        assertEquals("DUPLICATE", duplicate.importStatus());
        assertEquals(1, duplicate.fileSkipCount());
        assertEquals(0, duplicate.readCount());
        assertNull(duplicate.versionId());
        export(duplicate, "skipped", destination, true, BatchStatus.FAILED);
        assertNotEquals(first.fileName(), duplicate.fileName());
        assertEquals(first.sha256(), duplicate.sha256());

        byte[] correction = book(sheet -> cell(sheet, "G13").setCellValue("96"));
        // 食品の確定後、次の版の明細だけを失敗させる。
        jdbc.execute("ALTER TABLE FOOD_NUTRITION_MT ADD CONSTRAINT TEST_PARTIAL "
                + "CHECK (VERSION_ID <> " + (first.versionId() + 1) + " OR FOOD_NO <> '01002')");
        var partial = run("partial", correction, 2, null);
        assertEquals("STAGING", partial.errorLocation());
        assertEquals("FAILED", partial.versionStatus());
        export(partial, "unpublished", destination, true, BatchStatus.FAILED);
        assertEquals(2, partial.readCount());
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM FOOD_MT WHERE VERSION_ID = ?",
                Integer.class, partial.versionId()));
        assertEquals(0, details(partial.versionId()));
        assertCurrent(first.versionId(), 1);

        jdbc.execute("""
                ALTER TABLE FOOD_IMPORT_HISTORY ADD CONSTRAINT TEST_FINISH
                CHECK (REQUEST_ID <> 'before-publish' OR IMPORT_STATUS <> 'PUBLISHED')
                """);
        var rejected = run("before-publish", correction, 2, partial.importId());
        assertEquals("PUBLISH", rejected.errorLocation());
        assertEquals("FAILED", rejected.versionStatus());
        assertEquals(106, details(rejected.versionId()));
        assertCurrent(first.versionId(), 1);
        assertEquals(saved, mealService.detail(7, saved.mealId()));

        var layout = run("wrong-unit", book(sheet -> cell(sheet, "H11").setCellValue("mg")), 2, null);
        assertEquals("FAILED", layout.importStatus());
        assertTrue(layout.errorLocation().startsWith("表全体!H11"));
        assertCurrent(first.versionId(), 1);
        assertEquals(saved, mealService.detail(7, saved.mealId()));

        var retry = run("retry", correction, 2, rejected.importId());
        assertEquals("PUBLISHED", retry.importStatus());
        assertEquals(rejected.importId(), retry.retryOf());
        assertNotEquals(rejected.versionId(), retry.versionId());
        assertEquals(1, retry.updateCount());
        assertEquals(1, retry.skipCount());
        assertEquals(0, retry.insertCount());
        assertEquals(106, details(retry.versionId()));
        assertEquals("ARCHIVED", importService.findResult(first.importId()).versionStatus());
        // 初回の4表を揃えてから同日の別取込で上書きする。途中失敗した場合は再送する。
        String details = prefix + "food_nutrition.csv.gz";
        var resumed = export(first, "resend", destination, true, BatchStatus.COMPLETED);
        assertEquals(first.versionId(), resumed.getLong("publishedVersionId"));
        assertEquals("EXPORTED", resumed.getString("status"));
        assertEquals("category=1 food=2 nutrient=53 foodNutrition=106", resumed.getString("counts"));
        assertEquals(prefix, resumed.getString("prefix"));
        assertTrue(detailsCsv(objects.get(details)).contains("01001,ENERC_KCAL,95.0000,VALUE,95,"));
        var previous = Map.copyOf(objects);
        assertEquals(5, previous.size());
        var failure = spy(destination);
        doThrow(new IOException("中断")).when(failure).write(eq(details), any(), anyString());
        export(retry, "interrupted", failure, false, BatchStatus.FAILED);
        assertArrayEquals(previous.get(details), objects.get(details));
        assertEquals(5, objects.size());
        var current = export(retry, "current", destination, false, BatchStatus.COMPLETED);
        assertEquals("EXPORTED", current.getString("status"));
        assertEquals(prefix, current.getString("prefix"));
        assertEquals(retry.importId(), current.getLong("importId"));
        assertEquals(retry.versionId(), current.getLong("publishedVersionId"));
        var updated = Map.copyOf(objects);
        assertEquals(previous.keySet(), updated.keySet());
        assertTrue(detailsCsv(objects.get(details)).contains("01001,ENERC_KCAL,96.0000,VALUE,96,"));
        assertEquals("daily", new String(objects.get(daily), StandardCharsets.UTF_8));
        assertEquals(5, objects.size());
        assertEquals("VERIFIED", export(retry, "verify-retry", destination, true, BatchStatus.COMPLETED).getString("status"));
        assertEquals("DUPLICATE", run("old-copy", original, 1, null).importStatus());
        assertEquals("PREPARE", run("late", book(sheet -> cell(sheet, "G13").setCellValue("94")),
                1, null).errorLocation());
        assertCurrent(retry.versionId(), 2);
        var history = mealService.detail(7, saved.mealId());
        assertEquals(saved.items(), history.items());
        assertEquals(saved.totals(), history.totals());
        assertEquals(first.versionId(), history.sources().getFirst().versionId());
        assertEquals("144 kcal", mealService.reuse(7, saved.mealId(), input.date(), "DINNER")
                .items().getFirst().nutrients().stream().filter(n -> "ENERC_KCAL".equals(n.code()))
                .findFirst().orElseThrow().display());
        assertArrayEquals(updated.get(details), objects.get(details));

        byte[] next = book(sheet -> cell(sheet, "B14").setCellValue("01003"));
        try (var executor = Executors.newFixedThreadPool(2)) {
            var barrier = new CyclicBarrier(2);
            var attempts = List.of("left", "right").stream().map(name -> executor.submit(() -> {
                barrier.await(20, TimeUnit.SECONDS);
                return run(name, next, 3, null);
            })).toList();
            var left = attempts.getFirst().get(60, TimeUnit.SECONDS);
            var right = attempts.getLast().get(60, TimeUnit.SECONDS);
            var winner = "PUBLISHED".equals(left.importStatus()) ? left : right;
            var other = winner == left ? right : left;
            assertEquals("PUBLISHED", winner.importStatus());
            assertTrue(List.of("FAILED", "DUPLICATE").contains(other.importStatus()));
            assertNull(other.versionId());
            assertEquals(1, winner.insertCount());
            assertEquals(1, winner.removedCount());
            assertCurrent(winner.versionId(), 3);

            // 別の取込 ID でも同じ配置日なら直列化し、後から完了した一式だけが残る。
            var sameDay = List.of(first, retry).stream().map(source -> executor.submit(() -> {
                barrier.await(20, TimeUnit.SECONDS);
                return export(source, "same-day-" + source.importId(), destination, true, BatchStatus.COMPLETED);
            })).toList();
            for (var transfer : sameDay) {
                transfer.get(60, TimeUnit.SECONDS);
            }
            var latest = Arrays.equals(previous.get(details), objects.get(details)) ? previous : updated;
            for (var entry : latest.entrySet()) {
                assertArrayEquals(entry.getValue(), objects.get(entry.getKey()), entry.getKey());
            }
            assertEquals(5, objects.size());

            // 自動連携と同じ取込 ID の再送が重なっても、公開する一式は1つに限る。
            var transfers = List.of("automatic", "manual").stream().map(name -> executor.submit(() -> {
                barrier.await(20, TimeUnit.SECONDS);
                return export(winner, name, destination, "manual".equals(name), BatchStatus.COMPLETED);
            })).toList();
            var automatic = transfers.getFirst().get(60, TimeUnit.SECONDS);
            var manual = transfers.getLast().get(60, TimeUnit.SECONDS);
            assertEquals(automatic.getString("prefix"), manual.getString("prefix"));
            assertEquals(List.of("EXPORTED", "VERIFIED"),
                    List.of(automatic.getString("status"), manual.getString("status")).stream().sorted().toList());
        }

        // 同期実行した分析出力が失敗しても承認済みの版は公開されたままにする。
        var handoff = run("handoff", book(sheet -> cell(sheet, "D13").setCellValue("訂正食品")), 4, null);
        assertEquals("PUBLISHED", handoff.importStatus());
        assertEquals("EXPORTED", export(handoff, "resend-handoff", destination, true, BatchStatus.COMPLETED)
                .getString("status"));
        assertCurrent(handoff.versionId(), 4);
        rehearseRecovery(first, handoff, saved);
    }

    /**
     * 食品0件、値の異常と未承認の内容は区別して記録し、公開対象に含めない。
     *
     * @throws Exception
     *     原本準備またはジョブ起動に失敗した場合
     */
    @Test
    void recordsFileAndRowFailures() throws Exception {
        var empty = run("empty", book(sheet -> {
            sheet.removeRow(sheet.getRow(13));
            sheet.removeRow(sheet.getRow(12));
        }), 10, null);
        assertEquals(0, empty.readCount());
        assertEquals(0, empty.errorCount());
        assertTrue(empty.errorLocation().contains("食品件数"));
        var bad = run("invalid", book(sheet -> cell(sheet, "G13").setCellValue("未知の値")), 10, null);
        assertEquals(1, bad.errorCount());
        assertEquals(2, bad.readCount());
        assertTrue(bad.errorLocation().startsWith("表全体!G13"));
        assertFalse(bad.errorReason().contains("未知の値"));
        assertEquals("FAILED", bad.versionStatus());
        var unknown = run("unknown", new byte[] { 1, 2, 3 }, 0, null);
        assertEquals("SHA-256", unknown.errorLocation());
        assertNotNull(unknown.sha256());
        assertNull(unknown.versionId());
    }

    /**
     * 定時実行で前日分が未配置なら取込 ID を採番せず、出力も起動しない。
     *
     * @throws Exception
     *     試験ジョブの準備・実行に失敗した場合
     */
    @Test
    void completesScheduledRunWithoutInput() throws Exception {
        var output = spy(exportFiles(new ConcurrentHashMap<>()));
        var parameters = new JobParametersBuilder().addString("run.id", "absent").addString("requestId", "absent")
                .addString("scheduledTime", "2026-12-23T16:00:00Z").toJobParameters();
        var execution = operator.start(job("main.xlsx", new byte[] { 1 }, 1, output, true), parameters);
        assertEquals(BatchStatus.COMPLETED, execution.getStatus());
        assertEquals("NO_INPUT", execution.getExecutionContext().getString("status"));
        assertFalse(execution.getExecutionContext().containsKey("importId"));
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM FOOD_IMPORT_HISTORY WHERE REQUEST_ID = 'absent'", Integer.class));
        verifyNoInteractions(output);
    }

    /**
     * 運用手順の旧版切替を専用 DB で確認し、最大改訂順と食事の保存値が残ることを検証する。
     *
     * @param previous
     *     戻し先の成功履歴
     * @param current
     *     切替直前の成功履歴
     * @param saved
     *     初回公開時に保存した食事
     * @throws Exception
     *     遅着の再現に失敗した場合
     */
    private void rehearseRecovery(FoodImportResult previous, FoodImportResult current, MealRecord saved) throws Exception {
        new TransactionTemplate(manager).executeWithoutResult(status -> {
            assertEquals(current.versionId(), jdbc.queryForObject("""
                    SELECT VERSION_ID FROM FOOD_PUBLICATION WHERE PUBLICATION_ID = 1
                      AND ACTIVE_IMPORT_ID IS NULL AND GENERATION = 4 FOR UPDATE
                    """, Long.class));
            assertEquals(1, jdbc.update("""
                    UPDATE FOOD_VERSION SET VERSION_STATUS = 'ARCHIVED'
                    WHERE VERSION_ID = ? AND VERSION_STATUS = 'PUBLISHED'
                    """, current.versionId()));
            assertEquals(1, jdbc.update("""
                    UPDATE FOOD_VERSION SET VERSION_STATUS = 'PUBLISHED'
                    WHERE VERSION_ID = ? AND VERSION_STATUS = 'ARCHIVED'
                    """, previous.versionId()));
            assertEquals(1, jdbc.update("""
                    UPDATE FOOD_PUBLICATION SET VERSION_ID = ?, GENERATION = GENERATION + 1
                    WHERE PUBLICATION_ID = 1 AND VERSION_ID = ? AND GENERATION = 4 AND ACTIVE_IMPORT_ID IS NULL
                    """, previous.versionId(), current.versionId()));
        });
        assertCurrent(previous.versionId(), 5);
        assertEquals(4, jdbc.queryForObject("SELECT MAX_CORRECTION_NO FROM FOOD_PUBLICATION", Integer.class));
        assertEquals("ARCHIVED", importService.findResult(current.importId()).versionStatus());
        assertEquals(saved, mealService.detail(7, saved.mealId()));
        assertEquals("PREPARE", run("late-after-recovery", book(sheet -> cell(sheet, "G13").setCellValue("97")),
                3, null).errorLocation());
        assertCurrent(previous.versionId(), 5);
    }

    /**
     * 元の成功試行や未公開の試行を出力ジョブに渡し、実行履歴と結果を照合する。
     *
     * @param source
     *     取込履歴
     * @param run
     *     出力の起動識別子
     * @param files
     *     保存先
     * @param resend
     *     再送では履歴から版と配置日を復元する
     * @param status
     *     期待する結果
     * @return 出力ジョブの記録
     * @throws Exception
     *     ジョブ起動に失敗した場合
     */
    private ExecutionContext export(FoodImportResult source,
            String run, NutritionExportFiles files, boolean resend, BatchStatus status) throws Exception {
        var builder = new JobParametersBuilder().addString("run.id", run).addString("importId", source.importId().toString());
        if (!resend) {
            builder.addString("publishedVersionId", source.versionId().toString()).addString("targetDate", "20261222");
        }
        var config = new NutritionExportConfig();
        var tasklet = new NutritionExportTasklet(exportService, files);
        var step = config.nutritionExportStep(repository, manager, tasklet);
        var job = config.nutritionExportBatchJob(repository, step);
        var execution = operator.start(job, builder.toJobParameters());
        assertEquals(status, execution.getStatus());
        assertEquals(status.name(), jdbc.queryForObject(
                "SELECT STATUS FROM BATCH_JOB_EXECUTION WHERE JOB_EXECUTION_ID = ?", String.class, execution.getId()));
        return execution.getExecutionContext();
    }

    /**
     * 同日訂正した成分値の混在を検査する。
     *
     * @param content
     *     対象の版と取込IDの圧縮ファイル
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
     * 実際の起動パラメータを作り、ステップ終了後の JSON と MySQL の両方を検査する。
     *
     * @param request
     *     実行識別子
     * @param bytes
     *     今回の入力
     * @param correction
     *     合成ブックの訂正順。0なら承認しない
     * @param retry
     *     再試行元の取込 ID
     * @return 確定後の業務履歴
     * @throws Exception
     *     入力準備またはジョブ起動に失敗した場合
     */
    private FoodImportResult run(String request, byte[] bytes, int correction, Long retry) throws Exception {
        String file = "renamed".equals(request) ? "renamed.xlsx" : "main.xlsx";
        String key = "foods/import/20261222/" + file;
        var builder = new JobParametersBuilder().addString("requestId", request).addString("run.id", "run-" + request);
        boolean scheduled = "handoff".equals(request) || "renamed".equals(request);
        if (scheduled) {
            builder.addString("scheduledTime", "2026-12-22T16:00:00Z");
        } else {
            builder.addString("targetDate", "20261222").addString("objectKey", key);
        }
        if (retry != null) {
            builder.addString("retryOf", retry.toString());
        }
        var output = spy(exportFiles(new ConcurrentHashMap<>()));
        if ("handoff".equals(request)) {
            doThrow(new IOException("転送中断")).when(output).write(anyString(), any(), any());
        }
        var execution = operator.start(job(file, bytes, correction, output, scheduled), builder.toJobParameters());
        if ("handoff".equals(request)) {
            verify(output).write(anyString(), any(), any());
        } else {
            verifyNoInteractions(output);
        }
        long id = execution.getExecutionContext().getLong("importId");
        var result = importService.findResult(id);
        assertEquals(request, result.requestId());
        assertEquals(aws.backet(), result.bucketName());
        assertEquals(key, result.objectKey());
        assertNull(result.eventId());
        assertEquals(file, result.fileName());
        assertEquals(execution.getId(), result.jobExecutionId());
        assertEquals(LocalDate.of(2026, 12, 22), result.targetDate());
        assertNotNull(result.endedAt());
        boolean failed = "FAILED".equals(result.importStatus()) || "handoff".equals(request);
        assertEquals(failed ? BatchStatus.FAILED : BatchStatus.COMPLETED, execution.getStatus());
        assertEquals(execution.getStatus().name(), jdbc.queryForObject(
                "SELECT STATUS FROM BATCH_JOB_EXECUTION WHERE JOB_EXECUTION_ID = ?", String.class, execution.getId()));
        assertEquals(result.importStatus(), execution.getExecutionContext().getString("status"));
        if ("PUBLISHED".equals(result.importStatus())) {
            assertEquals(result.versionId(), execution.getExecutionContext().getLong("publishedVersionId"));
        } else {
            assertFalse(execution.getExecutionContext().containsKey("publishedVersionId"));
        }
        return result;
    }

    /**
     * 入出力先と承認定義を合成試験用に限定し、本番と同じ Job と Step を組み立てる。
     *
     * @param file
     *     配置日直下のファイル名
     * @param bytes
     *     合成ブック
     * @param correction
     *     訂正順。0なら未承認
     * @param output
     *     模擬 S3 の出力先
     * @param scheduled
     *     dev の予定時刻から起動する場合は true
     * @return 同期実行するジョブ
     * @throws BaseException
     *     代替応答の準備に失敗した場合
     */
    private Job job(String file, byte[] bytes, int correction, NutritionExportFiles output, boolean scheduled)
            throws BaseException {
        var config = new NutritionImportConfig();
        var s3 = mock(AwsS3Component.class);
        String key = "foods/import/20261222/" + file;
        when(s3.findObjectETag(key)).thenReturn("test-etag");
        when(s3.getS3ObjectByKey(key, FoodTableParser.MAX_BYTES)).thenReturn(bytes);
        var revision = new FoodTableRevision(file, FoodTableParser.digest(bytes), FoodTableLayout.UPDATED_ON,
                FoodTableLayout.UPDATED_ON, correction,
                new FoodImportCheck(Map.of("01", 2L), FoodTableLayout.EXPECTED.units(), STATUSES),
                "https://example.invalid", "試験用");
        var tasklet = new NutritionImportTasklet(importService, s3, aws,
                correction == 0 ? List.of() : List.of(revision));
        var step = config.nutritionImportStep(repository, manager, tasklet);
        var export = new NutritionExportConfig();
        var exportStep = export.nutritionExportStep(repository, manager, new NutritionExportTasklet(exportService, output));
        var settings = scheduled ? new SystemProperties("10", SystemProperties.Environment.DEV) : system;
        return config.nutritionImportBatchJob(repository, step, export.nutritionExportBatchJob(repository, exportStep),
                new NutritionImportValidator(settings, aws, List.of(revision)));
    }

    /**
     * 同時に公開された版が1件であり、失敗後の処理権も残っていないことを確認する。
     *
     * @param versionId
     *     公開中の版
     * @param generation
     *     期待する公開回数
     */
    private void assertCurrent(long versionId, int generation) {
        assertEquals(versionId, jdbc.queryForObject("""
                SELECT P.VERSION_ID FROM FOOD_PUBLICATION P JOIN FOOD_VERSION V ON V.VERSION_ID = P.VERSION_ID
                WHERE P.GENERATION = ? AND P.ACTIVE_IMPORT_ID IS NULL AND V.VERSION_STATUS = 'PUBLISHED'
                """, Long.class, generation));
    }

    /**
     * 指定版の確定済みの食品別成分を数える。
     *
     * @param versionId
     *     検査する版
     * @return 保存された明細行数
     */
    private int details(long versionId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM FOOD_NUTRITION_MT WHERE VERSION_ID = ?",
                Integer.class, versionId);
    }
}
