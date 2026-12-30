package jp.co.ha.business.component;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.mysql.MySQLContainer;

import jp.co.ha.business.aihealth.dto.AiHealthAnalysisPeriod;
import jp.co.ha.business.aihealth.service.AiHealthAggregationService;
import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.dto.MealRecord;
import jp.co.ha.business.food.dto.MealRecord.Input;
import jp.co.ha.business.food.dto.MealRecord.Selection;
import jp.co.ha.business.food.dto.NutritionSummary.Period;
import jp.co.ha.business.food.dto.NutritionTargets.Goals;
import jp.co.ha.business.food.service.FoodReferenceService;
import jp.co.ha.business.food.service.MealService;
import jp.co.ha.business.food.service.NutritionService;

/**
 * 実際の洗い替えと書込失敗を専用MySQLで再現する。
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
        try (var mysql = new MySQLContainer("mysql:9.7.4.1-work3g.1")) {
            mysql.start();
            var source = new DriverManagerDataSource(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword());
            Flyway.configure().dataSource(source).load().migrate();
            var jdbc = new JdbcTemplate(source);
            seed(jdbc);
            DashboardUserTransactionTest.userTransactionRunner()
                    .withBean(FoodReferenceService.class)
                    .withBean(MealService.class)
                    .withBean(NutritionService.class)
                    .withBean(AiHealthAggregationService.class)
                    .withPropertyValues("spring.datasource.url=" + mysql.getJdbcUrl(),
                            "spring.datasource.username=" + mysql.getUsername(),
                            "spring.datasource.password=" + mysql.getPassword())
                    .run(context -> {
                        var nutrition = context.getBean(NutritionService.class);
                        verifyGoals(nutrition, jdbc);
                        verifyMeals(context.getBean(MealService.class), nutrition, jdbc,
                                context.getBean(FoodReferenceService.class), context.getBean(AiHealthAggregationService.class));
                    });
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
        loadFoods(jdbc, 1);
    }

    /**
     * 同じ食品の訂正と別の食品の廃止を再現する。
     *
     * @param jdbc
     *     テスト DB
     * @param id
     *     訂正順
     */
    private void loadFoods(JdbcTemplate jdbc, int id) {
        jdbc.update("DELETE FROM FOOD_NUTRITION_MT");
        jdbc.update("DELETE FROM FOOD_MT");
        jdbc.update("DELETE FROM NUTRIENT_MT");
        jdbc.update("DELETE FROM FOOD_CATEGORY_MT");
        jdbc.update("""
                INSERT INTO FOOD_CATEGORY_MT VALUES ('01', '試験群', '試験版', '2024-01-01',
                  NULL, ?, '試験出典', 'https://example.invalid')
                """, id);
        jdbc.update("INSERT INTO NUTRIENT_MT VALUES ('ENERC_KCAL', '熱量', 'kcal', 0, 1)");
        for (int no = 1; no <= 3 - id; no++) {
            String number = "0100" + no;
            jdbc.update("""
                    INSERT INTO FOOD_MT (FOOD_NO, CATEGORY_CODE, INDEX_NO, FOOD_NAME,
                        SEARCH_NAME, COOKING_STATE, BASE_WEIGHT_G, REFUSE_RATE)
                    VALUES (?, '01', '0001', ?, '試験', 'ゆで', 100, 0)
                    """, number, "試験" + number + "-" + id);
            int amount = no == 2 ? 184 : 94 + id;
            jdbc.update("""
                    INSERT INTO FOOD_NUTRITION_MT VALUES (?, 'ENERC_KCAL', ?, ?, 'VALUE', NULL, FALSE)
                    """, number, amount, Integer.toString(amount));
        }
    }

    /**
     * 適用日前と同日上書き、全解除、他人の目標との分離を確認する。
     *
     * @param service
     *     目標の共通業務
     * @param jdbc
     *     テスト用接続
     */
    private void verifyGoals(NutritionService service, JdbcTemplate jdbc) {
        var today = LocalDate.now(ZoneId.of("Asia/Tokyo"));
        assertNull(service.goals(7, DAY).effectiveFrom());
        jdbc.update("""
                INSERT INTO NUTRITION_GOAL (SEQ_USER_ID, EFFECTIVE_FROM, ENERGY_KCAL)
                VALUES (7, '2024-04-30', 2000), (7, '2024-05-02', 1800), (8, '2024-05-01', 1900)
                """);
        var goals = new Goals(BigDecimal.valueOf(1700), new BigDecimal("55.5"), null, null);
        assertEquals(today, service.saveGoals(7, goals).effectiveFrom());
        assertEquals(goals, service.goals(7, null).goals());
        var clear = new Goals(null, null, null, null);
        service.saveGoals(7, clear);
        assertEquals(clear, service.goals(7, today).goals());
        assertEquals(today, service.goals(7, today).effectiveFrom());
        assertEquals(BigDecimal.valueOf(1900), service.goals(8, null).goals().energyKcal());
        assertEquals(BigDecimal.valueOf(1800), service.goals(7, DAY.plusDays(1)).goals().energyKcal());
        assertEquals(3, jdbc.queryForObject("SELECT COUNT(*) FROM NUTRITION_GOAL WHERE SEQ_USER_ID = 7",
                Integer.class));
        assertThrows(FoodSelectionException.class, () -> service.saveGoals(9, goals));
    }

    /**
     * 訂正前後と再利用結果を比較し、別人・別食の操作を検証する。
     *
     * @param service
     *     食事の共通業務
     * @param nutrition
     *     期間集計の共通業務
     * @param jdbc
     *     テスト用接続
     * @param foods
     *     食品の照合処理
     * @param aggregation
     *     本人の期間集計
     */
    private void verifyMeals(MealService service, NutritionService nutrition, JdbcTemplate jdbc,
            FoodReferenceService foods, AiHealthAggregationService aggregation) {
        var first = new Selection(null, "01001", foods.findCurrent("01001").orElseThrow().food().selectionHash(),
                BigDecimal.valueOf(150));
        var second = new Selection(null, "01002", foods.findCurrent("01002").orElseThrow().food().selectionHash(),
                BigDecimal.valueOf(50));
        var input = new Input(DAY, "LUNCH", "初回", List.of(first, second));
        long id = service.create(7, input).mealId();
        var original = service.detail(7, id);
        assertEquals("235 kcal", original.totals().getFirst().display());
        assertEquals(0, new BigDecimal("234.5").compareTo(original.totals().getFirst().total()));
        assertEquals(List.of(original), service.history(7, DAY, DAY, null, 0).items());
        service.register(7, "01002");
        service.register(7, "01002");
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
        service.register(7, "01001");
        var summaries = List.of(Period.DAY, Period.WEEK, Period.MONTH).stream()
                .map(period -> nutrition.summary(7, period, DAY)).toList();
        verifyAnalysisAcrossRefresh(aggregation, jdbc);
        assertEquals(summaries, List.of(Period.DAY, Period.WEEK, Period.MONTH).stream()
                .map(period -> nutrition.summary(7, period, DAY)).toList());
        assertEquals("試験01001-2", service.favorites(7, 0).items().stream().filter(item -> item.available())
                .findFirst().orElseThrow().food().foodName());
        service.unregister(7, "01001");
        assertEquals("試験01002-1", service.favorites(7, 0).items().getFirst().registeredName());
        var week = nutrition.summary(7, Period.WEEK, DAY);
        assertEquals(1, week.recordedDays());
        var energy = week.totals().getFirst();
        assertEquals(0, new BigDecimal("234.5").compareTo(energy.total()));
        assertEquals(BigDecimal.valueOf(2000), energy.goal());
        assertEquals(BigDecimal.valueOf(-1766), energy.difference());
        assertEquals(1L, week.sources().getFirst().correctionNo());
        assertEquals("NO_RECORD", week.days().getFirst().pfc().reason());
        assertEquals(FoodSelectionException.Reason.FOOD_CHANGED,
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
        var current = new Selection(null, "01001", draft.items().getFirst().food().selectionHash(),
                BigDecimal.valueOf(150));
        var reused = new Input(DAY, "DINNER", null, List.of(current));
        var copy = service.create(7, reused);
        assertNotEquals(id, copy.mealId());
        assertEquals("144 kcal", service.detail(7, copy.mealId()).totals().getFirst().display());
        assertEquals(original.items(), service.detail(7, id).items());
        var retired = new Selection(entries.getLast().detailId(), "01002", null, BigDecimal.valueOf(100));
        var mixed = new Input(DAY, "LUNCH", null, List.of(current, retired));
        assertEquals(3, service.update(7, id, 2, mixed).revision());
        var saved = service.detail(7, id);
        assertEquals("328 kcal", saved.totals().getFirst().display());
        assertEquals(2, saved.sources().size());
        assertEquals(retired.detailId(), saved.items().getLast().detailId());
        var mixedDay = nutrition.summary(7, Period.DAY, DAY);
        assertEquals(2, mixedDay.sources().size());
        assertEquals(0, BigDecimal.valueOf(472).compareTo(mixedDay.totals().getFirst().total()));
        verifyRollback(service, jdbc, current, saved);
        long revision = 3;
        for (String grams : List.of("0.1", "9999.9", "150.5", "100.0")) {
            var change = new Selection(retired.detailId(), retired.foodNo(), null, new BigDecimal(grams));
            revision = service.update(7, id, revision,
                    new Input(DAY, "LUNCH", null, List.of(saved.items().getFirst().selection(), change))).revision();
        }
        var restored = service.detail(7, id).items().getLast().nutrients().getFirst();
        assertEquals(0, new BigDecimal("184").compareTo(restored.baseAmount()));
        assertEquals(0, restored.baseAmount().compareTo(restored.value()));
        service.delete(7, id, revision);
        assertThrows(FoodSelectionException.class, () -> service.detail(7, id));
        assertThrows(FoodSelectionException.class, () -> service.delete(7, id, 3));
        assertTrue(service.history(7, DAY, DAY, "LUNCH", 0).items().isEmpty());
        var remaining = nutrition.summary(7, Period.MONTH, DAY);
        assertEquals(0, BigDecimal.valueOf(144).compareTo(remaining.totals().getFirst().total()));
        assertEquals(1, remaining.sources().size());
        for (int index = 0; index < 20; index++) {
            service.create(7, reused);
        }
        var page = service.history(7, DAY, DAY, null, 0);
        assertTrue(page.hasNext());
        assertEquals(20, page.items().size());
        assertEquals(copy.mealId(), service.history(7, DAY, DAY, null, 1).items().getFirst().mealId());
        assertTrue(service.history(7, DAY, DAY, null, 2).items().isEmpty());
        assertEquals(21, nutrition.summary(7, Period.DAY, DAY).totals().getFirst().itemCount());
        service.delete(8, other, 1);
        var empty = nutrition.summary(8, Period.DAY, DAY);
        assertEquals(0, empty.recordedDays());
        assertTrue(empty.sources().isEmpty());
        assertNull(empty.totals().getFirst().goal());
        assertEquals(BigDecimal.valueOf(1900), empty.days().getFirst().totals().getFirst().goal());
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
        var failure = new Selection(null, "01001", current.selectionHash(), BigDecimal.valueOf(777));
        var input = new Input(DAY, "SNACK", null, List.of(current, failure));
        var count = "SELECT (SELECT COUNT(*) FROM MEAL), (SELECT COUNT(*) FROM MEAL_DETAIL), "
                + "(SELECT COUNT(*) FROM MEAL_NUTRITION)";
        var before = jdbc.queryForList(count);
        assertThrows(DataAccessException.class, () -> service.create(7, input));
        assertThrows(DataAccessException.class, () -> service.update(7, saved.mealId(), 3, input));
        assertEquals(before, jdbc.queryForList(count));
        assertEquals(saved, service.detail(7, saved.mealId()));
    }

    /**
     * 専用MySQLで運動・食事・目標・計測を通し、マスタ洗い替え前後の統計と入力識別値を照合する。
     *
     * @param service
     *     共通集計処理
     * @param jdbc
     *     テスト専用接続
     */
    private void verifyAnalysisAcrossRefresh(AiHealthAggregationService service, JdbcTemplate jdbc) {
        var clock = java.time.Clock.systemUTC();
        var weekly = AiHealthAnalysisPeriod.scheduled(7, DAY.plusDays(1), clock);
        var monthly = AiHealthAnalysisPeriod.scheduled(30, DAY.plusDays(1), clock);
        assertTrue(service.aggregate(7, weekly).isEmpty());
        jdbc.update("""
                INSERT INTO HEALTH_INFO (SEQ_USER_ID, HEIGHT, WEIGHT, BMI, STANDARD_WEIGHT, HEALTH_INFO_REG_DATE,
                    SEQ_BMI_RANGE_MT_ID, REG_DATE, UPDATE_DATE, WAIST_CIRCUMFERENCE)
                VALUES (7, 170, 62, 21, 64, '2024-04-02', 1, NOW(), NOW(), 75),
                       (7, 170, 61, 21, 64, '2024-05-01', 1, NOW(), NOW(), 74),
                       (7, 170, 65, 22, 64, '2024-05-02', 1, NOW(), NOW(), 76),
                       (8, 170, 66, 22, 64, '2024-05-01 08:00:00', 1, NOW(), NOW(), 77)
                """);
        jdbc.update("""
                INSERT INTO WORKOUT (SEQ_WORKOUT_ID, SEQ_USER_ID, WORKOUT_DATE, DELETE_FLAG)
                VALUES (101, 7, '2024-05-01', FALSE), (102, 7, '2024-05-01', TRUE),
                       (103, 8, '2024-05-01', FALSE), (104, 7, '2024-05-02', FALSE)
                """);
        jdbc.update("""
                INSERT INTO WORKOUT_EXERCISE (SEQ_WORKOUT_ID, EXERCISE_NO, SEQ_EXERCISE_ID, DURATION_MINUTES)
                SELECT SEQ_WORKOUT_ID, 1, 1, 10 FROM WORKOUT
                """);
        jdbc.update("""
                INSERT INTO WORKOUT_SET (SEQ_WORKOUT_ID, EXERCISE_NO, SET_NO, WEIGHT_KG, REPETITIONS)
                VALUES (101, 1, 1, 20, 10), (101, 1, 2, 30, 5)
                """);
        var week = service.aggregate(7, weekly).orElseThrow();
        var month = service.aggregate(7, monthly).orElseThrow();
        assertEquals(1, week.input().coverage().health().days());
        assertEquals(2, month.input().coverage().health().days());
        assertEquals(new BigDecimal("-1.000"), month.input().body().waistCm().change());
        assertEquals(10, week.input().exercise().totals().minutes());
        assertEquals(new BigDecimal("350.00"), month.input().exercise().totals().volumeKgReps());
        assertEquals(1, week.input().nutrition().meals());
        var energy = week.input().nutrition().energyKcal();
        assertEquals(2, energy.itemCount());
        assertEquals(BigDecimal.valueOf(235), energy.total());
        assertEquals(BigDecimal.valueOf(2000), energy.target().total());
        assertEquals(month.input().nutrition().energyKcal().total(), energy.total());
        loadFoods(jdbc, 2);
        assertEquals(week, service.aggregate(7, weekly).orElseThrow());
        assertEquals(month, service.aggregate(7, monthly).orElseThrow());
    }
}
