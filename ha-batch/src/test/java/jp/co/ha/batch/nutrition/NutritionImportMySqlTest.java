package jp.co.ha.batch.nutrition;

import static jp.co.ha.batch.nutrition.FoodTableFixture.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.zip.GZIPInputStream;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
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
import org.testcontainers.mysql.MySQLContainer;

import jp.co.ha.batch.Application;
import jp.co.ha.batch.nutrition.NutritionImportTasklet.Receipt;
import jp.co.ha.business.food.dto.FoodImportCheck;
import jp.co.ha.business.food.service.FoodExportService;
import jp.co.ha.business.food.service.FoodImportService;
import jp.co.ha.db.dto.FoodImportResult;
import tools.jackson.databind.json.JsonMapper;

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
    /** 試験専用の原本と結果の置き場 */
    @TempDir
    Path directory;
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
    /** 確定後の状態を検査する独立した接続 */
    @Autowired
    private JdbcTemplate jdbc;
    /** 起動元と同じ JSON 形式の検証用 */
    @Autowired
    private JsonMapper json;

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
        var first = run("first", original, 1, null);
        assertEquals("PUBLISHED", first.importStatus());
        assertEquals(2, first.readCount());
        assertEquals(2, first.insertCount());
        assertEquals(12, first.excludedCount());
        assertEquals(0, first.errorCount());
        assertEquals(106, details(first.versionId()));
        assertCurrent(first.versionId(), 1);

        var daily = Files.createDirectories(directory.resolve("analysis/20261222")).resolve("healthinfo.csv.gz");
        Files.writeString(daily, "daily");
        var destination = new NutritionExportFiles.Local(directory);
        var interrupted = spy(destination);
        doThrow(new IOException("中断")).when(interrupted).write(endsWith("nutrient.csv.gz"), any(), isNull());
        var failed = export(first, "partial", interrupted, false, BatchStatus.FAILED);
        assertEquals("FAILED", failed.getString("status"));
        var firstPath = directory.resolve(failed.getString("prefix"));
        assertTrue(Files.isRegularFile(firstPath.resolve("food.csv.gz")));
        assertFalse(Files.exists(firstPath.resolve("_SUCCESS.json")));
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
        var retry = run("retry", correction, 2, rejected.importId());
        assertEquals("PUBLISHED", retry.importStatus());
        assertEquals(rejected.importId(), retry.retryOf());
        assertNotEquals(rejected.versionId(), retry.versionId());
        assertEquals(1, retry.updateCount());
        assertEquals(1, retry.skipCount());
        assertEquals(0, retry.insertCount());
        assertEquals(106, details(retry.versionId()));
        assertEquals("ARCHIVED", importService.findResult(first.importId()).versionStatus());
        var current = export(retry, "current", destination, false, BatchStatus.COMPLETED);
        assertEquals("EXPORTED", current.getString("status"));
        var currentPath = directory.resolve(current.getString("prefix"));
        assertNotEquals(firstPath, currentPath);
        assertTrue(Files.isRegularFile(currentPath.resolve("_SUCCESS.json")));
        var resumed = export(first, "resend", destination, true, BatchStatus.COMPLETED);
        assertEquals(first.versionId(), resumed.getLong("publishedVersionId"));
        assertEquals("EXPORTED", resumed.getString("status"));
        assertEquals("category=1 food=2 nutrient=53 foodNutrition=106", resumed.getString("counts"));
        assertEquals(firstPath, directory.resolve(resumed.getString("prefix")));
        assertTrue(Files.isRegularFile(firstPath.resolve("_SUCCESS.json")));
        assertEquals("daily", Files.readString(daily));
        assertTrue(detailsCsv(firstPath).contains("01001,ENERC_KCAL,95.0000,VALUE,95,"));
        assertTrue(detailsCsv(currentPath).contains("01001,ENERC_KCAL,96.0000,VALUE,96,"));
        assertEquals("VERIFIED", export(first, "verify", destination, true, BatchStatus.COMPLETED).getString("status"));
        assertEquals("DUPLICATE", run("old-copy", original, 1, null).importStatus());
        assertEquals("PREPARE", run("late", book(sheet -> cell(sheet, "G13").setCellValue("94")),
                1, null).errorLocation());
        assertCurrent(retry.versionId(), 2);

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

        // 結果ファイルが存在する場合は上書きせず、公開と取込成功は確定済みのままにする。
        Files.writeString(directory.resolve("handoff.json"), "existing");
        var handoff = run("handoff", book(sheet -> cell(sheet, "D13").setCellValue("訂正食品")), 4, null);
        assertEquals("PUBLISHED", handoff.importStatus());
        assertEquals("existing", Files.readString(directory.resolve("handoff.json")));
        assertCurrent(handoff.versionId(), 4);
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
        var tasklet = new NutritionExportTasklet(exportService, files, json);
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
     * @param path
     *     対象の版と取込IDの出力先
     * @return 食品別成分の展開結果
     * @throws IOException
     *     読取に失敗した場合
     */
    private String detailsCsv(Path path) throws IOException {
        try (var stream = new GZIPInputStream(Files.newInputStream(path.resolve("food_nutrition.csv.gz")))) {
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
        Path input = Files.write(directory.resolve(request + ".xlsx"), bytes);
        var builder = new JobParametersBuilder().addString("requestId", request).addString("run.id", "run-" + request)
                .addString("targetDate", "20261222").addString("filePath", input.toString());
        if (retry != null) {
            builder.addString("retryOf", retry.toString());
        }
        var execution = operator.start(job(bytes, correction), builder.toJobParameters());
        long id = execution.getExecutionContext().getLong("importId");
        var result = importService.findResult(id);
        assertEquals(request, result.requestId());
        assertEquals(execution.getId(), result.jobExecutionId());
        assertEquals(LocalDate.of(2026, 12, 22), result.targetDate());
        assertNotNull(result.endedAt());
        boolean failed = "FAILED".equals(result.importStatus()) || "handoff".equals(request);
        assertEquals(failed ? BatchStatus.FAILED : BatchStatus.COMPLETED, execution.getStatus());
        assertEquals(execution.getStatus().name(), jdbc.queryForObject(
                "SELECT STATUS FROM BATCH_JOB_EXECUTION WHERE JOB_EXECUTION_ID = ?", String.class, execution.getId()));
        if (!"handoff".equals(request)) {
            var receipt = json.readValue(Files.readAllBytes(directory.resolve(request + ".json")), Receipt.class);
            assertEquals(new Receipt(request, result.importStatus(), id,
                    "PUBLISHED".equals(result.importStatus()) ? result.versionId() : null, "20261222"), receipt);
        }
        return result;
    }

    /**
     * 入出力先と承認定義を合成試験用に限定し、本番と同じ Job と Step を組み立てる。
     *
     * @param bytes
     *     合成ブック
     * @param correction
     *     訂正順。0なら未承認
     * @return 同期実行するジョブ
     */
    private Job job(byte[] bytes, int correction) {
        var config = new NutritionImportConfig();
        var files = new NutritionImportFiles.Local(directory, directory);
        var revision = new FoodTableRevision("test.xlsx", FoodTableParser.digest(bytes), FoodTableLayout.UPDATED_ON,
                FoodTableLayout.UPDATED_ON, correction,
                new FoodImportCheck(Map.of("01", 2L), FoodTableLayout.EXPECTED.units(), STATUSES),
                "https://example.invalid", "試験用");
        var tasklet = new NutritionImportTasklet(importService, files,
                correction == 0 ? List.of() : List.of(revision), json);
        var step = config.nutritionImportStep(repository, manager, tasklet);
        return config.nutritionImportBatchJob(repository, step, files);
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
