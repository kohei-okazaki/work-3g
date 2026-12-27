package jp.co.ha.business.component;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.mysql.MySQLContainer;

import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.dto.MealRecord;
import jp.co.ha.business.food.dto.MealRecord.Input;
import jp.co.ha.business.food.dto.MealRecord.Selection;
import jp.co.ha.business.food.service.FoodReferenceService;
import jp.co.ha.business.food.service.MealService;

/**
 * 実際の公開切替と書込失敗を専用MySQLで再現する。
 *
 * @version 1.0.0
 */
@Tag("integration")
public class MealMySqlTest {

    /** 架空の記録日 */
    private static final LocalDate DAY = LocalDate.of(2024, 5, 1);

    /** 専用のデータベースで本人条件、訂正・廃止、同一世代の競合と原子性を検証する。 */
    @Test
    void keepsHistoricalValuesAndRollsBackFailedWrites() {
        try (var mysql = new MySQLContainer("mysql:9.7.4")) {
            mysql.start();
            var source = new DriverManagerDataSource(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword());
            Flyway.configure().dataSource(source).load().migrate();
            var jdbc = new JdbcTemplate(source);
            seed(jdbc);
            DashboardUserTransactionTest.userTransactionRunner()
                    .withBean(FoodReferenceService.class)
                    .withBean(MealService.class)
                    .withPropertyValues("spring.datasource.url=" + mysql.getJdbcUrl(),
                            "spring.datasource.username=" + mysql.getUsername(),
                            "spring.datasource.password=" + mysql.getPassword())
                    .run(context -> verifyMeals(context.getBean(MealService.class), jdbc));
        }
    }

    /**
     * 同じ番号の訂正と別の番号の廃止を含む2版を用意する。
     *
     * @param jdbc
     *     テスト専用接続
     */
    private void seed(JdbcTemplate jdbc) {
        jdbc.update("""
                INSERT INTO DASHBOARD_USER_INFO (SEQ_USER_ID, PASSWORD, MAIL_ADDRESS, PASSWORD_EXPIRE,
                    REG_DATE, UPDATE_DATE)
                VALUES (7, 'fixture', 'a@example.invalid', '2099-01-01', NOW(), NOW()),
                       (8, 'fixture', 'b@example.invalid', '2099-01-01', NOW(), NOW())
                """);
        for (int id = 1; id <= 2; id++) {
            jdbc.update("""
                    INSERT INTO FOOD_IMPORT_HISTORY (IMPORT_ID, REQUEST_ID, JOB_EXECUTION_ID, FILE_NAME,
                        TARGET_DATE, IMPORT_STATUS, SHA256, READ_COUNT, INSERT_COUNT, ENDED_AT)
                    VALUES (?, ?, ?, 'test.xlsx', CURRENT_DATE, 'PUBLISHED', REPEAT(?, 64), 1, 1, NOW())
                    """, id, "attempt-" + id, id, id);
            jdbc.update("""
                    INSERT INTO FOOD_VERSION (VERSION_ID, IMPORT_ID, START_GENERATION, EDITION, PUBLICATION_MONTH,
                        UPDATED_ON, CORRECTION_NO, CITATION, SOURCE_URL, LAYOUT_ID)
                    VALUES (?, ?, 0, '試験版', '2024-01', '2024-01-01', ?, '試験出典', 'https://example.invalid', 'test')
                    """, id, id, id);
            jdbc.update("INSERT INTO FOOD_CATEGORY_MT VALUES (?, '01', '試験群')", id);
            jdbc.update("INSERT INTO NUTRIENT_MT VALUES (?, 'ENERC_KCAL', '熱量', 'kcal', 0, 1)", id);
            for (int no = 1; no <= 3 - id; no++) {
                String number = "0100" + no;
                jdbc.update("""
                        INSERT INTO FOOD_MT (VERSION_ID, FOOD_NO, CATEGORY_CODE, INDEX_NO, FOOD_NAME,
                            SEARCH_NAME, COOKING_STATE, BASE_WEIGHT_G, REFUSE_RATE)
                        VALUES (?, ?, '01', '0001', ?, '試験', 'ゆで', 100, 0)
                        """, id, number, "試験" + number + "-" + id);
                int amount = no == 2 ? 184 : 94 + id;
                jdbc.update("""
                        INSERT INTO FOOD_NUTRITION_MT VALUES (?, ?, 'ENERC_KCAL', ?, ?, 'VALUE', NULL, FALSE)
                        """, id, number, amount, Integer.toString(amount));
            }
        }
        publish(jdbc, 1);
    }

    /**
     * 用意した版を公開し旧版は保持する。
     *
     * @param jdbc
     *     テスト用接続
     * @param versionId
     *     食品成分表の版ID
     */
    private void publish(JdbcTemplate jdbc, int versionId) {
        jdbc.update("UPDATE FOOD_VERSION SET VERSION_STATUS = 'ARCHIVED' WHERE VERSION_STATUS = 'PUBLISHED'");
        jdbc.update("UPDATE FOOD_VERSION SET VERSION_STATUS = 'PUBLISHED', PUBLISHED_AT = NOW() WHERE VERSION_ID = ?",
                versionId);
        jdbc.update("""
                UPDATE FOOD_PUBLICATION SET VERSION_ID = ?, GENERATION = ?, MAX_UPDATED_ON = '2024-01-01',
                    MAX_CORRECTION_NO = ? WHERE PUBLICATION_ID = 1
                """, versionId, versionId, versionId);
    }

    /**
     * 訂正前後と再利用結果を比較し、別人・別食の操作を検証する。
     *
     * @param service
     *     食事の共通業務
     * @param jdbc
     *     テスト用接続
     */
    private void verifyMeals(MealService service, JdbcTemplate jdbc) {
        var first = new Selection(null, "01001", 1L, BigDecimal.valueOf(150));
        var second = new Selection(null, "01002", 1L, BigDecimal.valueOf(50));
        var input = new Input(DAY, "LUNCH", "初回", List.of(first, second));
        long id = service.create(7, input).mealId();
        var original = service.detail(7, id);
        assertEquals("235 kcal", original.totals().getFirst().display());
        assertEquals(0, new BigDecimal("234.5").compareTo(original.totals().getFirst().total()));
        assertEquals(List.of(original), service.history(7, DAY, DAY, null, 0).items());
        service.register(7, "01002", 1);
        service.register(7, "01002", 1);
        assertEquals(1, service.favorites(7, 0).items().size());
        assertTrue(service.favorites(8, 0).items().isEmpty());
        assertThrows(FoodSelectionException.class, () -> service.unregister(8, "01002"));
        assertTrue(service.history(8, DAY, DAY, null, 0).items().isEmpty());
        assertThrows(FoodSelectionException.class, () -> service.detail(8, id));
        assertThrows(FoodSelectionException.class, () -> service.update(8, id, 1, input));
        assertThrows(FoodSelectionException.class, () -> service.delete(8, id, 1));
        assertThrows(FoodSelectionException.class, () -> service.reuse(8, id, DAY, "DINNER"));
        var entries = original.items().stream().map(MealRecord.Item::selection).toList();
        var edit = new Input(DAY, "LUNCH", "変更", entries);
        long other = service.create(8, input).mealId();
        assertThrows(FoodSelectionException.class, () -> service.update(8, other, 1, edit));
        assertThrows(FoodSelectionException.class, () -> service.update(7, id, 1,
                new Input(DAY, "LUNCH", null, List.of(entries.getFirst(), entries.getFirst()))));
        publish(jdbc, 2);
        assertEquals(FoodSelectionException.Reason.VERSION_CHANGED,
                assertThrows(FoodSelectionException.class, () -> service.create(7, input)).reason());
        assertEquals(2, service.update(7, id, 1, edit).revision());
        assertEquals(original.items(), service.detail(7, id).items());
        assertEquals(FoodSelectionException.Reason.STALE_MEAL,
                assertThrows(FoodSelectionException.class, () -> service.delete(7, id, 1)).reason());
        assertFalse(service.favorites(7, 0).items().getFirst().available());
        service.unregister(7, "01002");
        var draft = service.reuse(7, id, DAY, "DINNER");
        assertEquals("144 kcal", draft.items().getFirst().nutrients().getFirst().display());
        assertFalse(draft.items().getLast().available());
        var current = new Selection(null, "01001", 2L, BigDecimal.valueOf(150));
        var reused = new Input(DAY, "DINNER", null, List.of(current));
        var copy = service.create(7, reused);
        assertNotEquals(id, copy.mealId());
        assertEquals("144 kcal", service.detail(7, copy.mealId()).totals().getFirst().display());
        assertEquals(original.items(), service.detail(7, id).items());
        var retired = new Selection(entries.getLast().detailId(), "01002", 1L, BigDecimal.valueOf(100));
        var mixed = new Input(DAY, "LUNCH", null, List.of(current, retired));
        assertEquals(3, service.update(7, id, 2, mixed).revision());
        var saved = service.detail(7, id);
        assertEquals("328 kcal", saved.totals().getFirst().display());
        assertEquals(2, saved.sources().size());
        assertEquals(retired.detailId(), saved.items().getLast().detailId());
        verifyRollback(service, jdbc, current, saved);
        service.delete(7, id, 3);
        assertThrows(FoodSelectionException.class, () -> service.detail(7, id));
        assertThrows(FoodSelectionException.class, () -> service.delete(7, id, 3));
        assertTrue(service.history(7, DAY, DAY, "LUNCH", 0).items().isEmpty());
        for (int index = 0; index < 20; index++) {
            service.create(7, reused);
        }
        var page = service.history(7, DAY, DAY, null, 0);
        assertTrue(page.hasNext());
        assertEquals(20, page.items().size());
        assertEquals(copy.mealId(), service.history(7, DAY, DAY, null, 1).items().getFirst().mealId());
        assertTrue(service.history(7, DAY, DAY, null, 2).items().isEmpty());
    }

    /**
     * 2明細目の登録をDBで失敗させ、新規と更新で途中結果が残らないことを確認する。
     *
     * @param service
     *     食事の共通業務
     * @param jdbc
     *     テスト用接続
     * @param current
     *     新規明細
     * @param saved
     *     失敗前の食事
     */
    private void verifyRollback(MealService service, JdbcTemplate jdbc, Selection current, MealRecord saved) {
        jdbc.execute("ALTER TABLE MEAL_DETAIL ADD CONSTRAINT TEST_MEAL_FAILURE CHECK (WEIGHT_G <> 777)");
        var failure = new Selection(null, "01001", 2L, BigDecimal.valueOf(777));
        var input = new Input(DAY, "SNACK", null, List.of(current, failure));
        var count = "SELECT (SELECT COUNT(*) FROM MEAL), (SELECT COUNT(*) FROM MEAL_DETAIL), "
                + "(SELECT COUNT(*) FROM MEAL_NUTRITION)";
        var before = jdbc.queryForList(count);
        assertThrows(DataAccessException.class, () -> service.create(7, input));
        assertThrows(DataAccessException.class, () -> service.update(7, saved.mealId(), 3, input));
        assertEquals(before, jdbc.queryForList(count));
        assertEquals(saved, service.detail(7, saved.mealId()));
    }
}
