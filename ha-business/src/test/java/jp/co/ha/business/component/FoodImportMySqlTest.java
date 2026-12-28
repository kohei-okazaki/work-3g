package jp.co.ha.business.component;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.mysql.MySQLContainer;

import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.dto.FoodChunk;
import jp.co.ha.business.food.dto.FoodImportCheck;
import jp.co.ha.business.food.service.FoodImportService;
import jp.co.ha.business.food.service.FoodReferenceService;
import jp.co.ha.db.dto.FoodImportCounts;
import jp.co.ha.db.dto.FoodImportResult;
import jp.co.ha.db.entity.FoodCategoryMt;
import jp.co.ha.db.entity.FoodImportHistory;
import jp.co.ha.db.entity.FoodMt;
import jp.co.ha.db.entity.FoodNutritionMt;
import jp.co.ha.db.entity.FoodVersion;
import jp.co.ha.db.entity.NutrientMt;

/**
 * 専用 MySQL で実際の取込・参照サービスを通し、公開の原子性と失敗後の再試行を検証する。
 *
 * @version 1.0.0
 */
@Tag("integration")
public class FoodImportMySqlTest {

    /** 開発 DB と分離したテスト用 MySQL */
    private static final MySQLContainer mysql = new MySQLContainer("mysql:9.7.4");
    /** 架空の原表更新日 */
    private static final LocalDate UPDATED = LocalDate.of(2026, 3, 27);
    /** 初回の一食品 */
    private static final FoodImportCounts FIRST = new FoodImportCounts(1, 1, 0, 0, 0, 0, 0);
    /** 同一番号の訂正 */
    private static final FoodImportCounts CHANGE = new FoodImportCounts(1, 0, 1, 0, 0, 0, 0);
    /** トランザクション確定後の状態を外部から照合する接続 */
    private static JdbcTemplate jdbc;

    /** 空の DB に全マイグレーションを適用する。 */
    @BeforeAll
    static void createSchema() {
        mysql.start();
        var source = new DriverManagerDataSource(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword());
        Flyway.configure().dataSource(source).load().migrate();
        jdbc = new JdbcTemplate(source);
    }

    /** 専用コンテナを終了する。 */
    @AfterAll
    static void stopDatabase() {
        mysql.stop();
    }

    /** 公開直前の障害で旧版と公開世代を維持し、失敗時と同じ内容・訂正順で再試行する。 */
    @Test
    void switchesOnlyCompleteVersionsAndPreservesBothSources() {
        withServices((imports, reference) -> {
            var first = prepare(imports, "first", "a", 1, null);
            long id = first.versionId();
            assertTrue(reference.findCurrent("01039").isEmpty());
            assertThrows(IllegalStateException.class,
                    () -> imports.prepare(version(first.importId(), 1), "a".repeat(64)));
            assertEquals("RUNNING", imports.findResult(first.importId()).importStatus());
            imports.stage(first.importId(), chunk(id, "95", false));
            assertTrue(reference.findAtVersion(id, "01039").isEmpty());
            assertEquals(FoodSelectionException.Reason.NOT_PUBLISHED,
                    assertThrows(FoodSelectionException.class, reference::catalog).reason());
            imports.publish(first.importId(), check(false), FIRST);
            var original = reference.findCurrent("01039").orElseThrow();
            assertEquals("01039", original.food().foodNo());
            assertEquals("01", original.food().categoryCode());
            assertEquals("ゆで", original.food().cookingState());
            assertEquals(new BigDecimal("100.00"), original.food().baseWeightG());
            assertEquals(new BigDecimal("95.0000"), original.nutrients().getFirst().amount());
            assertEquals("kcal", original.nutrients().getFirst().unit());
            assertEquals("ZERO", original.nutrients().get(1).valueStatus());
            assertEquals(new BigDecimal("0.0000"), original.nutrients().get(1).amount());
            assertEquals("UNMEASURED", original.nutrients().get(2).valueStatus());
            assertNull(original.nutrients().get(2).amount());
            assertEquals("-", original.nutrients().get(2).rawValue());
            assertEquals("照合済み", original.version().verificationNote());
            assertEquals("01039", reference.search("試験　 ゆで", "01", 0, null)
                    .items().getFirst().food().foodNo());
            var serving = reference.serving("01039", id, BigDecimal.valueOf(150));
            assertEquals(0, new BigDecimal("142.5").compareTo(serving.nutrients().getFirst().value()));
            assertEquals("143 kcal", serving.nutrients().getFirst().display());
            assertEquals("0 mg", serving.nutrients().get(1).display());
            assertEquals("未測定", serving.nutrients().get(2).display());

            var rejected = prepare(imports, "reject", "b", 2, null);
            imports.stage(rejected.importId(), chunk(rejected.versionId(), "96", true));
            assertEquals(original, reference.findCurrent("01039").orElseThrow());
            assertTrue(reference.findAtVersion(rejected.versionId(), "01039").isEmpty());
            // 公開先を書き換えた後の最後の履歴更新だけを失敗させる。
            jdbc.execute("""
                    ALTER TABLE FOOD_IMPORT_HISTORY ADD CONSTRAINT TEST_LAST_WRITE
                    CHECK (REQUEST_ID <> 'reject' OR IMPORT_STATUS <> 'PUBLISHED')
                    """);
            assertThrows(DataAccessException.class, () -> imports.publish(rejected.importId(), check(true), CHANGE));
            assertEquals(original, reference.findCurrent("01039").orElseThrow());
            var failed = imports.findResult(rejected.importId());
            assertEquals("FAILED", failed.importStatus());
            assertEquals("FAILED", failed.versionStatus());
            assertEquals("PUBLISH", failed.errorLocation());
            assertNotNull(failed.endedAt());
            assertTrue(reference.findAtVersion(failed.versionId(), "01039").isEmpty());
            assertEquals(1L, jdbc.queryForObject("""
                    SELECT GENERATION FROM FOOD_PUBLICATION
                    WHERE ACTIVE_IMPORT_ID IS NULL AND VERSION_ID = ? AND MAX_CORRECTION_NO = 1
                    """, Long.class, id));

            var retry = prepare(imports, "retry", "b", 2, failed.importId());
            assertNotEquals(rejected.versionId(), retry.versionId());
            imports.stage(retry.importId(), chunk(retry.versionId(), "96", true));
            imports.publish(retry.importId(), check(true), CHANGE);
            var current = reference.findCurrent("01039").orElseThrow();
            assertEquals(4, current.nutrients().size());
            assertEquals(new BigDecimal("96.0000"), current.nutrients().getFirst().amount());
            assertEquals(new BigDecimal("99999999.9999"), current.nutrients().getLast().amount());
            assertEquals("†", current.nutrients().getLast().noteMark());
            assertEquals("ARCHIVED", imports.findResult(first.importId()).versionStatus());
            var previous = reference.findAtVersion(id, "01039").orElseThrow();
            assertEquals(original.nutrients(), previous.nutrients());
            assertEquals("first.xlsx", imports.findResult(previous.version().importId()).fileName());
            var result = imports.findResult(current.version().importId());
            assertEquals("PUBLISHED", result.importStatus());
            assertEquals("PUBLISHED", result.versionStatus());
            assertEquals(failed.importId(), result.retryOf());
            assertEquals(failed.sha256(), result.sha256());
            assertEquals("foods/import/20260410/retry.xlsx", result.objectKey());
            assertEquals("example", result.bucketName());
            assertEquals("retry.xlsx", result.fileName());
            assertEquals(81L, result.jobExecutionId());
            assertEquals(1, result.updateCount());
            assertNotNull(current.version().publishedAt());
            assertEquals("FAILED", prepare(imports, "archived", "a", 1, null).importStatus());
            var repeated = prepare(imports, "repeated", "B", 2, null);
            assertEquals("RUNNING", repeated.importStatus());
            assertNotEquals(retry.versionId(), repeated.versionId());
            imports.stage(repeated.importId(), chunk(repeated.versionId(), "96", true));
            imports.publish(repeated.importId(), check(true), CHANGE);
            assertEquals(repeated.versionId(), reference.findCurrent("01039").orElseThrow().version().versionId());
            assertEquals("ARCHIVED", imports.findResult(retry.importId()).versionStatus());
            assertEquals(0, imports.findResult(repeated.importId()).fileSkipCount());
            assertThrows(IllegalStateException.class, () -> imports.stage(first.importId(), chunk(id, "97", false)));
            assertEquals("PUBLISHED", imports.findResult(first.importId()).importStatus());
            assertEquals(FoodSelectionException.Reason.VERSION_CHANGED,
                    assertThrows(FoodSelectionException.class, () -> reference.search(null, null, 1, id)).reason());
            verifyFoodPages(imports, reference);
        });
    }

    /** 取得前と版作成時の失敗を区別し、判明済みのファイル内容を追跡する。 */
    @Test
    void recordsFailuresBeforeAndAfterDownload() {
        withServices((imports, reference) -> {
            long before = imports.start(new FoodImportHistory("local", 82L, null, null, null,
                    null, "test.xlsx", UPDATED));
            var empty = new FoodImportCounts(0, 0, 0, 0, 0, 0, 0);
            imports.fail(before, empty, "INPUT", "取得失敗");
            assertNull(imports.findResult(before).sha256());
            long after = imports.start(source("invalid-edition", before));
            // 同日の訂正版が既に公開されていても遅着判定を通過し、公表年月の制約で失敗する。
            var invalid = new FoodVersion(after, "版", "2026-13", UPDATED.plusDays(1), null, 1,
                    "出典", "https://example.invalid", "test", null);
            assertThrows(DataAccessException.class, () -> imports.prepare(invalid, "f".repeat(64)));
            var result = imports.findResult(after);
            assertEquals("FAILED", result.importStatus());
            assertEquals("PREPARE", result.errorLocation());
            assertEquals("f".repeat(64), result.sha256());
            assertNull(result.versionId());
            assertNull(jdbc.queryForObject("SELECT ACTIVE_IMPORT_ID FROM FOOD_PUBLICATION", Long.class));
        });
    }

    /** 推定、微量、欠損の原表記とエネルギー採用印を別々に保持する。 */
    @Test
    void storesSpecialValuesWithoutForcingZero() {
        withServices((imports, reference) -> {
            var attempt = prepare(imports, "symbols", "f", 10, null);
            long id = attempt.versionId();
            var sample = chunk(id, "1", false);
            var values = List.of(
                    new FoodNutritionMt(id, "01039", "CHOAVLM", new BigDecimal("1.3"), "(1.3)", "ESTIMATED", null, true),
                    new FoodNutritionMt(id, "01039", "P", BigDecimal.ZERO, "(0)", "ESTIMATED_ZERO", null, false),
                    new FoodNutritionMt(id, "01039", "FE", null, "Tr", "TRACE", null, false),
                    new FoodNutritionMt(id, "01039", "NA", null, "(Tr)", "ESTIMATED_TRACE", null, false),
                    new FoodNutritionMt(id, "01039", "ID", null, "*", "NO_STANDARD", null, false),
                    new FoodNutritionMt(id, "01039", "K", null, null, "MISSING", null, false));
            var definitions = new ArrayList<NutrientMt>();
            for (var value : values) {
                definitions.add(new NutrientMt(id, value.nutrientCode(), "試験成分", "g", 1, definitions.size() + 1));
            }
            imports.stage(attempt.importId(), new FoodChunk(sample.categories(), definitions, sample.foods(), values));
            assertEquals(4, jdbc.queryForObject("""
                    SELECT COUNT(*) FROM FOOD_NUTRITION_MT WHERE VERSION_ID = ? AND AMOUNT IS NULL
                    """, Integer.class, id));
            assertEquals(1, jdbc.queryForObject("""
                    SELECT COUNT(*) FROM FOOD_NUTRITION_MT WHERE VERSION_ID = ?
                    AND ENERGY_USED AND VALUE_STATUS = 'ESTIMATED' AND AMOUNT = 1.3 AND RAW_VALUE = '(1.3)'
                    """, Integer.class, id));
            assertEquals(1, jdbc.queryForObject("""
                    SELECT COUNT(*) FROM FOOD_NUTRITION_MT WHERE VERSION_ID = ?
                    AND VALUE_STATUS = 'ESTIMATED_ZERO' AND AMOUNT = 0 AND RAW_VALUE = '(0)'
                    """, Integer.class, id));
            assertTrue(reference.findAtVersion(id, "01039").isEmpty());
            assertTrue(reference.findCurrent("01039").stream().noneMatch(item -> item.version().versionId() == id));
            imports.fail(attempt.importId(), FIRST, "VALIDATE", "この版では空欄を許可しない");
        });
    }

    /** 競合した一方が、他方の処理権を解放しないことを別接続で確認する。 */
    @Test
    void allowsExactlyOneConcurrentClaim() {
        withServices((imports, reference) -> {
            var barrier = new CyclicBarrier(2);
            try (var pool = Executors.newFixedThreadPool(2)) {
                var attempts = List.of("concurrent-a", "concurrent-b").stream()
                        .map(name -> pool.submit(() -> {
                            long importId = imports.start(source(name, null));
                            barrier.await(10, TimeUnit.SECONDS);
                            return imports.prepare(version(importId, 8), "d".repeat(64));
                        })).toList();
                var a = attempts.getFirst().get(20, TimeUnit.SECONDS);
                var b = attempts.getLast().get(20, TimeUnit.SECONDS);
                var winner = a.versionId() == null ? b : a;
                var other = a.versionId() == null ? a : b;
                assertEquals("RUNNING", winner.importStatus());
                assertEquals("FAILED", other.importStatus());
                assertNull(other.versionId());
                assertEquals(winner.importId(), jdbc.queryForObject(
                        "SELECT ACTIVE_IMPORT_ID FROM FOOD_PUBLICATION", Long.class));
                imports.fail(winner.importId(), FIRST, "表全体!A13", "架空の解析エラー");
                assertEquals("表全体!A13", imports.findResult(winner.importId()).errorLocation());
            }
        });
    }

    /** 失敗試行の途中行を再利用せず、重複、外部キー、状態と精度、組合せ不足を検出する。 */
    @Test
    void rejectsInconsistentRowsAndIncompleteMatrix() {
        withServices((imports, reference) -> {
            var duplicate = prepare(imports, "dup-row", "e", 9, null);
            var rows = chunk(duplicate.versionId(), "1", false);
            imports.stage(duplicate.importId(), rows);
            assertThrows(DataAccessException.class, () -> imports.stage(duplicate.importId(),
                    new FoodChunk(List.of(), List.of(), rows.foods(), List.of())));
            assertEquals("FAILED", imports.findResult(duplicate.importId()).versionStatus());

            var missing = prepare(imports, "missing", "e", 9, duplicate.importId());
            var next = chunk(missing.versionId(), "1", false);
            imports.stage(missing.importId(), new FoodChunk(next.categories(), next.nutrients(), next.foods(),
                    next.values().subList(0, 2)));
            assertThrows(IllegalStateException.class, () -> imports.publish(missing.importId(), check(false), FIRST));
            assertTrue(reference.findAtVersion(missing.versionId(), "01039").isEmpty());

            var tooPrecise = prepare(imports, "scale", "e", 9, null);
            assertThrows(IllegalArgumentException.class, () -> imports.stage(tooPrecise.importId(),
                    chunk(tooPrecise.versionId(), "1.00001", false)));
            var overflow = prepare(imports, "digits", "e", 9, null);
            assertThrows(DataAccessException.class, () -> imports.stage(overflow.importId(),
                    chunk(overflow.versionId(), "100000000", false)));
            assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM FOOD_MT WHERE VERSION_ID = ?",
                    Integer.class, overflow.versionId()));
            var invalid = prepare(imports, "invalid", "e", 9, null);
            var data = chunk(invalid.versionId(), "1", false);
            imports.stage(invalid.importId(), new FoodChunk(data.categories(), data.nutrients(), data.foods(), List.of()));
            var wrongZero = new FoodNutritionMt(invalid.versionId(), "01039", "FE", BigDecimal.ZERO, "-",
                    "UNMEASURED", null, false);
            assertThrows(DataAccessException.class, () -> imports.stage(invalid.importId(),
                    new FoodChunk(List.of(), List.of(), List.of(), List.of(wrongZero))));
            assertThrows(DataAccessException.class, () -> jdbc.update("""
                    INSERT INTO FOOD_NUTRITION_MT (VERSION_ID, FOOD_NO, NUTRIENT_CODE, VALUE_STATUS, RAW_VALUE, ENERGY_USED)
                    VALUES (?, '01039', 'FE', 'UNMEASURED', '-', FALSE)
                    """, overflow.versionId()));
            assertNull(jdbc.queryForObject("SELECT ACTIVE_IMPORT_ID FROM FOOD_PUBLICATION", Long.class));
        });
    }

    /**
     * テスト用 DB に対して本番と同じ Mapper スキャン・取引管理で各サービスを組み立てる。
     *
     * @param scenario
     *     実行する手順
     */
    private void withServices(Scenario scenario) {
        DashboardUserTransactionTest.userTransactionRunner()
                .withBean(FoodImportService.class)
                .withBean(FoodReferenceService.class)
                .withPropertyValues("spring.datasource.url=" + mysql.getJdbcUrl(),
                        "spring.datasource.username=" + mysql.getUsername(),
                        "spring.datasource.password=" + mysql.getPassword())
                .run(context -> scenario.verify(context.getBean(FoodImportService.class),
                        context.getBean(FoodReferenceService.class)));
    }

    /**
     * ファイル名と独立した内容の識別子で版を準備する。
     *
     * @param imports
     *     取込サービス
     * @param name
     *     試行名
     * @param digit
     *     チェックサム用の16進数字
     * @param correction
     *     同日訂正順
     * @param retry
     *     再試行元。初回は未指定
     * @return 準備結果
     */
    private FoodImportResult prepare(FoodImportService imports, String name, String digit, int correction, Long retry) {
        long importId = imports.start(source(name, retry));
        return imports.prepare(version(importId, correction), digit.repeat(64));
    }

    /**
     * 架空の配置元を作る。
     *
     * @param name
     *     試行名
     * @param retry
     *     再試行元。初回は未指定
     * @return 取込履歴
     */
    private FoodImportHistory source(String name, Long retry) {
        return new FoodImportHistory(name, 81L, retry, "event-" + name, "example",
                "foods/import/20260410/" + name + ".xlsx", name + ".xlsx", LocalDate.of(2026, 4, 10));
    }

    /**
     * 配置日が更新日と異なる架空の版を作る。
     *
     * @param importId
     *     取込ID
     * @param correction
     *     同日訂正順
     * @return 版情報
     */
    private FoodVersion version(long importId, int correction) {
        return new FoodVersion(importId, "試験版", "2023-04", UPDATED, UPDATED, correction,
                "試験出典", "https://example.invalid/source", "test", "照合済み");
    }

    /**
     * 未測定を含む一食品の期待値を返す。
     *
     * @param extra
     *     成分が追加された版か
     * @return 検証基準
     */
    private FoodImportCheck check(boolean extra) {
        return new FoodImportCheck(Map.of("01", 1L),
                extra ? Map.of("ENERC_KCAL", "kcal", "NA", "mg", "FE", "mg", "NEW", "μg")
                        : Map.of("ENERC_KCAL", "kcal", "NA", "mg", "FE", "mg"),
                Map.of("VALUE", extra ? 2L : 1L, "ZERO", 1L, "UNMEASURED", 1L));
    }

    /**
     * 表示順を登録順から独立させ、訂正時に列を増やさず成分を追加する。
     *
     * @param id
     *     版ID
     * @param energy
     *     基準値
     * @param extra
     *     追加の成分を含める場合は true
     * @return 登録対象
     */
    private FoodChunk chunk(long id, String energy, boolean extra) {
        var nutrients = new ArrayList<>(List.of(new NutrientMt(id, "NA", "成分2", "mg", 0, 2),
                new NutrientMt(id, "FE", "成分3", "mg", 2, 3),
                new NutrientMt(id, "ENERC_KCAL", "熱量", "kcal", 0, 1)));
        var values = new ArrayList<>(List.of(
                new FoodNutritionMt(id, "01039", "FE", null, "-", "UNMEASURED", null, false),
                new FoodNutritionMt(id, "01039", "NA", BigDecimal.ZERO, "0", "ZERO", null, false),
                new FoodNutritionMt(id, "01039", "ENERC_KCAL", new BigDecimal(energy), energy, "VALUE", null, false)));
        if (extra) {
            nutrients.add(new NutrientMt(id, "NEW", "追加成分", "μg", 4, 4));
            values.add(new FoodNutritionMt(id, "01039", "NEW", new BigDecimal("99999999.9999"),
                    "99999999.9999†", "VALUE", "†", false));
        }
        return new FoodChunk(List.of(new FoodCategoryMt(id, "01", "試験群")), nutrients,
                List.of(new FoodMt(id, "01039", "01", "1567-1", "試験　ゆで", "試験 ゆで", "ゆで",
                        new BigDecimal("100"), 0, "試験用の備考")), values);
    }

    /** 同じコンテキスト上の取込と参照を使う検証手順。 */
    @FunctionalInterface
    public interface Scenario {

        /**
         * 公開処理と照会を実行する。
         *
         * @param imports
         *     取込サービス
         * @param reference
         *     参照サービス
         * @throws Exception
         *     並行実行に失敗した場合
         */
        void verify(FoodImportService imports, FoodReferenceService reference) throws Exception;
    }

    /**
     * 登録順と食品番号が異なる新版を公開し、旧版にしかない食品を選択対象から外す。
     *
     * @param imports
     *     版の取込
     * @param reference
     *     画面とAPIで共通の検索・換算
     */
    private void verifyFoodPages(FoodImportService imports, FoodReferenceService reference) {
        var next = prepare(imports, "pages", "1", 3, null);
        long id = next.versionId();
        var foods = new ArrayList<FoodMt>();
        var amounts = new ArrayList<FoodNutritionMt>();
        for (int index = 22; index > 0; index--) {
            String number = index == 22 ? "02001" : "01%03d".formatted(index);
            String name = index == 21 ? "食品 ABC" : "食品 A%_";
            foods.add(new FoodMt(id, number, number.substring(0, 2), "%04d".formatted(index), name, name,
                    index == 1 ? "炊き" : "焼き", BigDecimal.valueOf(100), 0, null));
            amounts.add(new FoodNutritionMt(id, number, "ENERC_KCAL", BigDecimal.valueOf(149 + index),
                    Integer.toString(149 + index), "VALUE", null, false));
        }
        imports.stage(next.importId(), new FoodChunk(
                List.of(new FoodCategoryMt(id, "02", "別群"), new FoodCategoryMt(id, "01", "試験群")),
                List.of(new NutrientMt(id, "ENERC_KCAL", "熱量", "kcal", 0, 1)), foods, amounts));
        var check = new FoodImportCheck(Map.of("01", 21L, "02", 1L),
                Map.of("ENERC_KCAL", "kcal"), Map.of("VALUE", 22L));
        imports.publish(next.importId(), check, new FoodImportCounts(22, 22, 0, 0, 0, 1, 0));

        var first = reference.search(null, "01", 0, null);
        assertTrue(first.hasNext());
        assertEquals(20, first.items().size());
        assertEquals("01001", first.items().getFirst().food().foodNo());
        assertEquals("炊き", first.items().getFirst().food().cookingState());
        assertEquals("焼き", first.items().get(1).food().cookingState());
        assertEquals("01020", first.items().getLast().food().foodNo());
        assertEquals("169 kcal", first.items().getLast().nutrients().getFirst().display());
        var last = reference.search(null, "01", 1, id);
        assertFalse(last.hasNext());
        assertEquals(1, last.items().size());
        assertEquals("01021", last.items().getFirst().food().foodNo());
        assertTrue(reference.search(null, "01", 2, id).items().isEmpty());
        var exact = reference.search(" 食品　 Ａ％＿ ", "01", 0, id);
        assertEquals(first.items(), exact.items());
        assertFalse(exact.hasNext());
        assertTrue(reference.search("%_", null, 0, id).hasNext());
        assertThrows(FoodSelectionException.class, () -> reference.serving("01039", id, BigDecimal.ONE));
        assertEquals("225 kcal", reference.serving("01001", id, BigDecimal.valueOf(150))
                .nutrients().getFirst().display());
    }
}
