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
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.mysql.MySQLContainer;

import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.dto.FoodChunk;
import jp.co.ha.business.food.dto.FoodImportCheck;
import jp.co.ha.business.food.service.FoodImportService;
import jp.co.ha.business.food.service.FoodReferenceService;
import jp.co.ha.db.dto.FoodCitation;
import jp.co.ha.db.dto.FoodImportCounts;
import jp.co.ha.db.dto.FoodImportResult;
import jp.co.ha.db.entity.FoodCategoryMt;
import jp.co.ha.db.entity.FoodImportHistory;
import jp.co.ha.db.entity.FoodMt;
import jp.co.ha.db.entity.FoodNutritionMt;
import jp.co.ha.db.entity.NutrientMt;

/**
 * 専用 MySQL で実際の取込・参照サービスを通し、洗い替えの原子性と失敗後の再試行を検証する。
 *
 * @version 1.0.0
 */
@Tag("integration")
public class FoodImportMySqlTest {

    /** 開発 DB と分離したテスト用 MySQL */
    private static final MySQLContainer mysql = new MySQLContainer("mysql:9.7.4.1-work3g.1");
    /** 架空の原表更新日 */
    private static final LocalDate UPDATED = LocalDate.of(2026, 3, 27);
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

    /** 登録の失敗、同じ原本の再取込、旧原本への復旧と結果の照合を確認する。 */
    @Test
    void replacesOnlyCompleteTables() {
        withServices((imports, reference) -> {
            var first = prepare(imports, "first", "a", 1, null);
            imports.replace(first.importId(), citation(1), chunk("95", false), check(false), 0);
            var original = reference.findCurrent("01039").orElseThrow();
            assertEquals("01", original.food().categoryCode());
            assertEquals("ゆで", original.food().cookingState());
            assertEquals(new BigDecimal("100.00"), original.food().baseWeightG());
            assertEquals(new BigDecimal("95.0000"), original.nutrients().getFirst().baseAmount());
            assertEquals("ZERO", original.nutrients().get(1).status());
            assertEquals("UNMEASURED", original.nutrients().get(2).status());
            assertEquals("-", original.nutrients().get(2).rawValue());
            assertEquals("01039", reference.search("試験　 ゆで", "01", 0).items().getFirst().food().foodNo());
            var serving = reference.serving("01039", BigDecimal.valueOf(150));
            assertEquals(0, new BigDecimal("142.5").compareTo(serving.nutrients().getFirst().value()));
            assertEquals("143 kcal", serving.nutrients().getFirst().display());
            assertEquals("0 mg", serving.nutrients().get(1).display());
            assertEquals("未測定", serving.nutrients().get(2).display());

            var rejected = prepare(imports, "reject", "b", 2, null);
            assertThrows(DataAccessException.class, () -> imports.replace(rejected.importId(),
                    citation(2), chunk("100000000", false), check(false), 0));
            assertEquals(original, reference.findCurrent("01039").orElseThrow());
            var failed = imports.findResult(rejected.importId());
            assertEquals("FAILED", failed.importStatus());
            assertEquals("REPLACE", failed.errorLocation());
            assertNotNull(failed.endedAt());
            var mismatch = prepare(imports, "wrong", "b", 2, null);
            var wrong = new FoodImportCheck(Map.of("02", 1L), check(false).units(), check(false).statusCounts());
            assertThrows(IllegalStateException.class, () -> imports.replace(mismatch.importId(),
                    citation(2), chunk("96", false), wrong, 0));
            assertEquals(original, reference.findCurrent("01039").orElseThrow());
            var retry = prepare(imports, "retry", "b", 2, failed.importId());
            imports.replace(retry.importId(), citation(2), chunk("96", true), check(true), 0);
            var current = reference.findCurrent("01039").orElseThrow();
            assertEquals(4, current.nutrients().size());
            assertEquals(new BigDecimal("96.0000"), current.nutrients().getFirst().value());
            assertEquals(new BigDecimal("99999999.9999"), current.nutrients().getLast().value());
            assertEquals("†", current.nutrients().getLast().noteMark());
            var result = imports.findResult(retry.importId());
            assertEquals("SUCCESS", result.importStatus());
            assertEquals(failed.importId(), result.retryOf());
            assertEquals(failed.sha256(), result.sha256());
            assertEquals("foods/import/20260410/retry.xlsx", result.objectKey());
            assertEquals("example", result.bucketName());
            assertEquals("retry.xlsx", result.fileName());
            assertEquals(81L, result.jobExecutionId());
            assertEquals(1, result.insertCount());
            assertEquals(FoodSelectionException.Reason.FOOD_CHANGED,
                    assertThrows(FoodSelectionException.class, () -> reference.selected("01039",
                            original.food().selectionHash(), BigDecimal.ONE)).reason());
            var repeated = prepare(imports, "repeated", "B", 2, null);
            imports.replace(repeated.importId(), citation(2), chunk("96", true), check(true), 0);
            assertEquals(current, reference.findCurrent("01039").orElseThrow());
            assertEquals(4, jdbc.queryForObject("SELECT COUNT(*) FROM FOOD_NUTRITION_MT", Integer.class));
            var restore = prepare(imports, "restore", "a", 1, null);
            imports.replace(restore.importId(), citation(1), chunk("95", false), check(false), 0);
            assertEquals(original, reference.findCurrent("01039").orElseThrow());
            assertThrows(IllegalStateException.class,
                    () -> imports.replace(first.importId(), citation(1), chunk("97", false), check(false), 0));
            assertEquals(original, reference.findCurrent("01039").orElseThrow());
            verifyFoodPages(imports, reference);
            assertTrue(reference.findCurrent("01039").isEmpty());
        });
    }

    /** 取得に失敗した場合も試行を確認できる。 */
    @Test
    void recordsFailuresBeforeAndAfterDownload() {
        withServices((imports, reference) -> {
            var empty = new FoodImportCounts(0, 0, 0, 0);
            long before = imports.start(source("before", null));
            imports.fail(before, empty, "INPUT", "取得失敗");
            assertNull(imports.findResult(before).sha256());
            long after = imports.start(source("after", null));
            imports.recordChecksum(after, "f".repeat(64), null);
            imports.fail(after, empty, "SHA-256", "原本不一致");
            assertEquals("FAILED", imports.findResult(after).importStatus());
            assertEquals("f".repeat(64), imports.findResult(after).sha256());
        });
    }

    /** 特殊値の原表記と状態を確認する。 */
    @Test
    void storesSpecialValuesWithoutForcingZero() {
        withServices((imports, reference) -> {
            var attempt = prepare(imports, "symbols", "f", 10, null);
            var sample = chunk("1", false);
            var values = List.of(
                    new FoodNutritionMt("01039", "CHOAVLM", new BigDecimal("1.3"), "(1.3)", "ESTIMATED", null, true),
                    new FoodNutritionMt("01039", "P", BigDecimal.ZERO, "(0)", "ESTIMATED_ZERO", null, false),
                    new FoodNutritionMt("01039", "FE", null, "Tr", "TRACE", null, false),
                    new FoodNutritionMt("01039", "NA", null, "(Tr)", "ESTIMATED_TRACE", null, false),
                    new FoodNutritionMt("01039", "ID", null, "*", "NO_STANDARD", null, false),
                    new FoodNutritionMt("01039", "K", null, null, "MISSING", null, false));
            var definitions = new ArrayList<NutrientMt>();
            for (var value : values) {
                definitions.add(new NutrientMt(value.nutrientCode(), "試験成分", "g", 1, definitions.size() + 1));
            }
            var check = new FoodImportCheck(Map.of("01", 1L),
                    Map.of("CHOAVLM", "g", "P", "g", "FE", "g", "NA", "g", "ID", "g", "K", "g"),
                    Map.of("ESTIMATED", 1L, "ESTIMATED_ZERO", 1L, "TRACE", 1L, "ESTIMATED_TRACE", 1L,
                            "NO_STANDARD", 1L, "MISSING", 1L));
            imports.replace(attempt.importId(), citation(10),
                    new FoodChunk(sample.categories(), definitions, sample.foods(), values), check, 0);
            assertEquals(4, jdbc.queryForObject("""
                    SELECT COUNT(*) FROM FOOD_NUTRITION_MT WHERE AMOUNT IS NULL
                    """, Integer.class));
            assertEquals(1, jdbc.queryForObject("""
                    SELECT COUNT(*) FROM FOOD_NUTRITION_MT WHERE ENERGY_USED AND VALUE_STATUS = 'ESTIMATED' AND AMOUNT = 1.3 AND RAW_VALUE = '(1.3)'
                    """, Integer.class));
            assertEquals(1, jdbc.queryForObject("""
                    SELECT COUNT(*) FROM FOOD_NUTRITION_MT WHERE VALUE_STATUS = 'ESTIMATED_ZERO' AND AMOUNT = 0 AND RAW_VALUE = '(0)'
                    """, Integer.class));
            assertEquals(6, reference.findCurrent("01039").orElseThrow().nutrients().size());
        });
    }

    /** 別接続からの同時実行は1件だけ受け付ける。 */
    @Test
    void allowsExactlyOneConcurrentImport() {
        withServices((imports, reference) -> {
            var barrier = new CyclicBarrier(2);
            try (var pool = Executors.newFixedThreadPool(2)) {
                var attempts = List.of("concurrent-a", "concurrent-b").stream()
                        .map(name -> pool.submit(() -> {
                            barrier.await(10, TimeUnit.SECONDS);
                            try {
                                return imports.start(source(name, null));
                            } catch (DuplicateKeyException conflict) {
                                assertTrue(conflict.getMessage().contains("UK_FOOD_RUNNING"));
                                return null;
                            }
                        })).toList();
                var a = attempts.getFirst().get(20, TimeUnit.SECONDS);
                var b = attempts.getLast().get(20, TimeUnit.SECONDS);
                assertNotEquals(a == null, b == null);
                long winner = a == null ? b : a;
                assertEquals("RUNNING", imports.findResult(winner).importStatus());
                imports.fail(winner, new FoodImportCounts(0, 0, 1, 0), "表全体!A13", "架空の解析エラー");
                assertEquals("表全体!A13", imports.findResult(winner).errorLocation());
            }
        });
    }

    /**
     * 専用 DB の業務処理を起動する。
     *
     * @param scenario
     *     検証内容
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
     * 履歴を作成し、ファイルのチェックサムと出典を記録する。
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
        imports.recordChecksum(importId, digit.repeat(64), citation(correction));
        return imports.findResult(importId);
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
     * 試験用の出典を返す。
     *
     * @param correction
     *     訂正順
     * @return 試験用の出典
     */
    private FoodCitation citation(int correction) {
        return new FoodCitation("試験版", UPDATED, UPDATED, correction, "試験出典", "https://example.invalid/source");
    }

    /**
     * 未測定を含む一食品の期待値を返す。
     *
     * @param extra
     *     成分を追加するか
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
     * @param energy
     *     基準値
     * @param extra
     *     追加の成分を含める場合は true
     * @return 登録対象
     */
    private FoodChunk chunk(String energy, boolean extra) {
        var nutrients = new ArrayList<>(List.of(new NutrientMt("NA", "成分2", "mg", 0, 2),
                new NutrientMt("FE", "成分3", "mg", 2, 3),
                new NutrientMt("ENERC_KCAL", "熱量", "kcal", 0, 1)));
        var values = new ArrayList<>(List.of(
                new FoodNutritionMt("01039", "FE", null, "-", "UNMEASURED", null, false),
                new FoodNutritionMt("01039", "NA", BigDecimal.ZERO, "0", "ZERO", null, false),
                new FoodNutritionMt("01039", "ENERC_KCAL", new BigDecimal(energy), energy, "VALUE", null, false)));
        if (extra) {
            nutrients.add(new NutrientMt("NEW", "追加成分", "μg", 4, 4));
            values.add(new FoodNutritionMt("01039", "NEW", new BigDecimal("99999999.9999"),
                    "99999999.9999†", "VALUE", "†", false));
        }
        return new FoodChunk(List.of(new FoodCategoryMt("01", "試験群")), nutrients,
                List.of(new FoodMt("01039", "01", "1567-1", "試験　ゆで", "試験 ゆで", "ゆで",
                        new BigDecimal("100"), 0, "試験用の備考")), values);
    }

    /** 同じコンテキスト上の取込と参照を使う検証手順。 */
    @FunctionalInterface
    public interface Scenario {

        /**
         * 洗い替え処理と照会を実行する。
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
     * 登録順と食品番号が異なるマスタで洗い替え、廃止食品を選択対象から外す。
     *
     * @param imports
     *     マスタの取込
     * @param reference
     *     画面とAPIで共通の検索・換算
     */
    private void verifyFoodPages(FoodImportService imports, FoodReferenceService reference) {
        var next = prepare(imports, "pages", "1", 3, null);
        var foods = new ArrayList<FoodMt>();
        var amounts = new ArrayList<FoodNutritionMt>();
        for (int index = 22; index > 0; index--) {
            String number = index == 22 ? "02001" : "01%03d".formatted(index);
            String name = index == 21 ? "食品 ABC" : "食品 A%_";
            foods.add(new FoodMt(number, number.substring(0, 2), "%04d".formatted(index), name, name,
                    index == 1 ? "炊き" : "焼き", BigDecimal.valueOf(100), 0, null));
            amounts.add(new FoodNutritionMt(number, "ENERC_KCAL", BigDecimal.valueOf(149 + index),
                    Integer.toString(149 + index), "VALUE", null, false));
        }
        var table = new FoodChunk(
                List.of(new FoodCategoryMt("02", "別群"), new FoodCategoryMt("01", "試験群")),
                List.of(new NutrientMt("ENERC_KCAL", "熱量", "kcal", 0, 1)), foods, amounts);
        var check = new FoodImportCheck(Map.of("01", 21L, "02", 1L),
                Map.of("ENERC_KCAL", "kcal"), Map.of("VALUE", 22L));
        imports.replace(next.importId(), citation(3), table, check, 0);

        var first = reference.search(null, "01", 0);
        assertTrue(first.hasNext());
        assertEquals(20, first.items().size());
        assertEquals("01001", first.items().getFirst().food().foodNo());
        assertEquals("炊き", first.items().getFirst().food().cookingState());
        assertEquals("焼き", first.items().get(1).food().cookingState());
        assertEquals("01020", first.items().getLast().food().foodNo());
        assertEquals("169 kcal", first.items().getLast().nutrients().getFirst().display());
        var last = reference.search(null, "01", 1);
        assertFalse(last.hasNext());
        assertEquals(1, last.items().size());
        assertEquals("01021", last.items().getFirst().food().foodNo());
        assertTrue(reference.search(null, "01", 2).items().isEmpty());
        var exact = reference.search(" 食品　 Ａ％＿ ", "01", 0);
        assertEquals(first.items(), exact.items());
        assertFalse(exact.hasNext());
        assertTrue(reference.search("%_", null, 0).hasNext());
        assertThrows(FoodSelectionException.class, () -> reference.serving("01039", BigDecimal.ONE));
        assertEquals("225 kcal", reference.serving("01001", BigDecimal.valueOf(150))
                .nutrients().getFirst().display());
    }
}
