package jp.co.ha.business.food.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import jp.co.ha.business.db.crud.AiHealthInvalidationService;
import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.dto.NutritionSummary.Period;
import jp.co.ha.business.food.dto.NutritionTargets.Goals;
import jp.co.ha.db.dto.DailyMealCount;
import jp.co.ha.db.dto.DailyNutrientSum;
import jp.co.ha.db.dto.DashboardUserRecoveryInfo;
import jp.co.ha.db.dto.FoodCitation;
import jp.co.ha.db.entity.NutritionGoal;
import jp.co.ha.db.mapper.DashboardUserInfoMapper;
import jp.co.ha.db.mapper.MealDetailMapper;
import jp.co.ha.db.mapper.MealNutritionMapper;
import jp.co.ha.db.mapper.NutritionGoalMapper;

/**
 * 期間境界、明細の欠損と目標変更を共通業務の戻り値で検証する。
 *
 * @version 1.0.0
 */
public class NutritionServiceTest {

    /** 年をまたぐ週の初日 */
    private static final LocalDate MONDAY = LocalDate.of(2020, 12, 28);
    /** 同じ週の日曜 */
    private static final LocalDate SUNDAY = MONDAY.plusDays(6);
    /** 有効な本人 */
    private final DashboardUserInfoMapper users = mock(DashboardUserInfoMapper.class);
    /** 適用目標の履歴 */
    private final NutritionGoalMapper goals = mock(NutritionGoalMapper.class);
    /** 食事日と明細数 */
    private final MealDetailMapper meals = mock(MealDetailMapper.class);
    /** 保存済みの成分別小計 */
    private final MealNutritionMapper nutrients = mock(MealNutritionMapper.class);
    /** AI健康分析の失効処理 */
    private final AiHealthInvalidationService invalidationService = mock(AiHealthInvalidationService.class);
    /** 画面とAPIの共通業務 */
    private final NutritionService nutritionService = new NutritionService(
            invalidationService, users, goals, meals, nutrients);

    /** 有効な本人と登録時の出典を用意する。 */
    @BeforeEach
    void setUp() {
        when(users.findCurrentVersion(7)).thenReturn(1L);
        when(users.lockActiveDashboardUser(7)).thenReturn(new DashboardUserRecoveryInfo(7, null, 1));
        when(meals.findSources(7, MONDAY, SUNDAY)).thenReturn(
                List.of(new FoodCitation("版", MONDAY, null, 1, "出典", "url")));
    }

    /** 月曜始まりへ広げず、出典や食品マスタを取得せずに指定範囲を集計する。 */
    @Test
    void summarizesRollingDatesWithoutSources() {
        var from = MONDAY.plusDays(2);
        var to = from.plusDays(29);
        var summary = nutritionService.summaryBetween(7, from, to);
        assertEquals(from, summary.from());
        assertEquals(to, summary.to());
        assertEquals(30, summary.days().size());
        assertTrue(summary.sources().isEmpty());
        verify(meals).countByDate(7, from, to);
        verify(nutrients).sumByDateAndStatus(7, from, to);
        verify(goals).findEffective(7, from, to);
        verifyNoMoreInteractions(meals);
        when(users.findCurrentVersion(8)).thenReturn(null);
        assertThrows(FoodSelectionException.class, () -> nutritionService.summaryBetween(8, from, to));
        assertThrows(FoodSelectionException.class, () -> nutritionService.summaryBetween(7, to, from));
        assertThrows(FoodSelectionException.class, () -> nutritionService.summaryBetween(7, null, to));
        assertThrows(FoodSelectionException.class, () -> nutritionService.summaryBetween(7, from, null));
    }

    /** 期間境界と日別の未丸め値、目標の適用日、PFCの分母を照合する。 */
    @Test
    void sumsUnroundedValuesAndTargetsAcrossYears() {
        var week = List.of(new DailyMealCount(MONDAY, 2), new DailyMealCount(SUNDAY, 1));
        when(meals.countByDate(7, MONDAY, SUNDAY)).thenReturn(week);
        when(nutrients.sumByDateAndStatus(7, MONDAY, SUNDAY)).thenReturn(List.of(
                amount(MONDAY, "ENERC_KCAL", "kcal", 0, 2, "234.5"),
                amount(MONDAY, "PROT-", "g", 1, 2, "12.15"),
                amount(MONDAY, "FAT-", "g", 1, 2, "5.60"),
                amount(MONDAY, "CHOCDF-", "g", 1, 2, "38.45"),
                amount(SUNDAY, "ENERC_KCAL", "kcal", 0, 1, "95"),
                amount(SUNDAY, "PROT-", "g", 1, 1, "2.6"),
                amount(SUNDAY, "FAT-", "g", 1, 1, "0.4"),
                amount(SUNDAY, "CHOCDF-", "g", 1, 1, "21.6")));
        when(goals.findEffective(7, MONDAY, SUNDAY)).thenReturn(List.of(
                new NutritionGoal(7, MONDAY.minusDays(1), BigDecimal.valueOf(2000), BigDecimal.TEN, null, null),
                new NutritionGoal(7, SUNDAY.minusDays(1), BigDecimal.valueOf(1800), null, null, null)));
        var summary = nutritionService.summary(7, Period.WEEK, SUNDAY);
        assertEquals(MONDAY, summary.from());
        assertEquals(SUNDAY, summary.to());
        assertEquals(2, summary.recordedDays());
        assertEquals(7, summary.days().size());
        assertEquals(1, summary.sources().size());
        verify(meals).findSources(7, MONDAY, SUNDAY);
        var total = summary.totals().getFirst();
        assertEquals(new BigDecimal("329.5"), total.total());
        assertEquals(BigDecimal.valueOf(165), total.average());
        assertEquals(BigDecimal.valueOf(3800), total.goal());
        assertEquals(BigDecimal.valueOf(-3471), total.difference());
        assertEquals(new BigDecimal("8.7"), total.achievementRate());
        assertEquals(3, total.knownCount());
        assertThrows(UnsupportedOperationException.class, () -> summary.days().clear());
        assertThrows(UnsupportedOperationException.class, () -> summary.totals().clear());
        assertThrows(UnsupportedOperationException.class, () -> summary.sources().clear());
        assertThrows(UnsupportedOperationException.class, () -> summary.days().getFirst().totals().clear());
        assertThrows(UnsupportedOperationException.class, () -> total.flags().clear());
        assertEquals("330 kcal", total.display());
        assertEquals(total.total(), summary.days().stream().map(day -> day.totals().getFirst().total())
                .filter(java.util.Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add));
        var first = summary.days().getFirst();
        assertEquals("235 kcal", first.totals().getFirst().display());
        assertEquals(new BigDecimal("121.5"), first.totals().get(1).achievementRate());
        assertNull(summary.totals().get(1).goal());
        assertNull(summary.totals().get(1).difference());
        assertEquals(new BigDecimal("19.2"), first.pfc().proteinPct());
        assertEquals(new BigDecimal("19.9"), first.pfc().fatPct());
        assertEquals(new BigDecimal("60.8"), first.pfc().carbohydratePct());
        assertEquals(new BigDecimal("16.7"), summary.pfc().proteinPct());
        assertNull(summary.pfc().reason());
        assertEquals("食事未登録", summary.days().get(1).totals().getFirst().display());
        assertEquals("NO_RECORD", summary.days().get(1).pfc().reason());
    }

    /** 明細にない成分、状態別の欠損とゼロ、同じコードの別単位を混同しない。 */
    @Test
    void keepsMissingNutrientsSeparate() {
        when(meals.countByDate(7, MONDAY, MONDAY))
                .thenReturn(List.of(new DailyMealCount(MONDAY, 2)));
        when(nutrients.sumByDateAndStatus(7, MONDAY, MONDAY)).thenReturn(List.of(
                new DailyNutrientSum(MONDAY, "FIB-", "繊維", "g", 1, "ESTIMATED_ZERO", 1, BigDecimal.ZERO),
                new DailyNutrientSum(MONDAY, "FIB-", "繊維", "g", 1, "UNMEASURED", 1, null),
                new DailyNutrientSum(MONDAY, "FAT-", "脂質", "g", 1, "TRACE", 2, null),
                new DailyNutrientSum(MONDAY, "THIA", "ビタミン", "mg", 2, "ESTIMATED", 2, new BigDecimal("0.065")),
                amount(MONDAY, "CA", "mg", 0, 1, "9"),
                amount(MONDAY, "CA", "g", 1, 1, "0.1"),
                amount(MONDAY, "NACL_EQ", "g", 1, 2, "0.45")));
        var summary = nutritionService.summary(7, Period.DAY, MONDAY);
        var fiber = summary.totals().getFirst();
        assertEquals("PARTIAL", fiber.status());
        assertEquals(BigDecimal.ZERO, fiber.total());
        assertEquals(List.of("ESTIMATED_ZERO", "UNMEASURED"), fiber.flags());
        assertEquals(1, fiber.knownCount());
        assertEquals(2, fiber.itemCount());
        assertNull(fiber.average());
        assertNull(fiber.achievementRate());
        assertEquals("UNKNOWN", summary.totals().get(1).status());
        assertNull(summary.totals().get(1).total());
        assertEquals(List.of("TRACE"), summary.totals().get(1).flags());
        assertEquals("INCOMPLETE", summary.pfc().reason());
        assertNull(summary.pfc().proteinPct());
        assertEquals(new BigDecimal("0.07"), summary.totals().get(2).average());
        assertEquals(List.of("ESTIMATED"), summary.totals().get(2).flags());
        assertEquals(List.of("MISSING"), summary.totals().get(3).flags());
        assertEquals(BigDecimal.valueOf(9), summary.totals().get(3).total());
        assertEquals(new BigDecimal("0.1"), summary.totals().get(4).total());
        assertEquals(new BigDecimal("0.5"), summary.totals().get(5).average());
    }

    /** 成分表のゼロは数値に含め、PFCの分母が0なら比率だけを未算出とする。 */
    @Test
    void distinguishesZeroEnergyFromNoMeals() {
        when(meals.countByDate(7, MONDAY, MONDAY)).thenReturn(List.of(new DailyMealCount(MONDAY, 1)));
        when(goals.findEffective(7, MONDAY, MONDAY)).thenReturn(List.of(
                new NutritionGoal(7, MONDAY, BigDecimal.TEN, null, null, null)));
        when(nutrients.sumByDateAndStatus(7, MONDAY, MONDAY)).thenReturn(
                List.of("ENERC_KCAL", "PROT-", "FAT-", "CHOCDF-", "NACL_EQ", "FIB-").stream()
                        .map(code -> new DailyNutrientSum(MONDAY, code, code, code.equals("ENERC_KCAL") ? "kcal" : "g",
                                1, "ZERO", 1, BigDecimal.ZERO)).toList());
        var result = nutritionService.summary(7, Period.DAY, MONDAY);
        assertEquals("COMPLETE", result.totals().getFirst().status());
        assertEquals(new BigDecimal("0.0"), result.totals().getFirst().achievementRate());
        assertEquals("ZERO_ENERGY", result.pfc().reason());
        assertNull(result.pfc().fatPct());
        assertNull(result.pfc().carbohydratePct());
        when(goals.findEffective(7, SUNDAY, SUNDAY)).thenReturn(List.of(
                new NutritionGoal(7, MONDAY, BigDecimal.TEN, null, null, null)));
        var empty = nutritionService.summary(7, Period.DAY, SUNDAY);
        assertEquals(BigDecimal.TEN, empty.days().getFirst().totals().getFirst().goal());
        assertNull(empty.totals().getFirst().goal());
        assertNull(empty.totals().getFirst().achievementRate());
        assertEquals("NO_RECORD", empty.totals().getFirst().status());
        assertNull(empty.totals().getFirst().total());
        assertNull(empty.totals().getFirst().average());
        assertEquals(0, empty.recordedDays());
    }

    /** うるう月の初日と末日の未丸め値を合算し、日別の表示値の合計と区別する。 */
    @Test
    void sumsUnroundedValuesForLeapMonth() {
        var first = LocalDate.of(2024, 2, 1);
        var last = LocalDate.of(2024, 2, 29);
        when(meals.countByDate(7, first, last)).thenReturn(List.of(
                new DailyMealCount(first, 1), new DailyMealCount(last, 1)));
        when(nutrients.sumByDateAndStatus(7, first, last)).thenReturn(List.of(
                amount(first, "ENERC_KCAL", "kcal", 0, 1, "500.45"),
                amount(last, "ENERC_KCAL", "kcal", 0, 1, "999.45")));
        var month = nutritionService.summary(7, Period.MONTH, last);
        var energy = month.totals().getFirst();
        assertEquals(new BigDecimal("1499.90"), energy.total());
        assertEquals(energy.total(), month.days().stream().map(day -> day.totals().getFirst().total())
                .filter(java.util.Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add));
        assertEquals("500 kcal", month.days().getFirst().totals().getFirst().display());
        assertEquals("999 kcal", month.days().getLast().totals().getFirst().display());
        assertEquals("1500 kcal", energy.display());
        assertEquals(BigDecimal.valueOf(750), energy.average());
    }

    /** うるう日、月境界と当日打ち切りを確認する。 */
    @Test
    void clipsPeriodsToTokyoToday() {
        var leap = nutritionService.summary(7, Period.MONTH, LocalDate.of(2024, 2, 13));
        assertEquals(LocalDate.of(2024, 2, 29), leap.to());
        assertEquals(29, leap.days().size());
        var today = LocalDate.now(ZoneId.of("Asia/Tokyo"));
        var month = nutritionService.summary(7, Period.MONTH, today);
        assertEquals(today, month.to());
        assertEquals(today.getDayOfMonth(), month.days().size());
        assertEquals(today, nutritionService.summary(7, Period.WEEK, today).to());
        assertEquals(LocalDate.of(2021, 1, 4), nutritionService.summary(7, Period.WEEK, SUNDAY.plusDays(1)).from());
        assertEquals(31, nutritionService.summary(7, Period.MONTH, MONDAY).days().size());
    }

    /** 項目単位で最小値・最大値、解除、同日更新、別人と無効値の拒否を検証する。 */
    @Test
    void validatesAndAppliesDailySettings() {
        var today = LocalDate.now(ZoneId.of("Asia/Tokyo"));
        var min = new BigDecimal("0.1");
        var max = new BigDecimal("9999.9");
        var input = new Goals(BigDecimal.valueOf(99999), min, max, null);
        assertNull(nutritionService.goals(7, null).effectiveFrom());
        assertEquals(input, nutritionService.saveGoals(7, input).goals());
        var saved = new NutritionGoal(7, today, input.energyKcal(), min, max, null);
        verify(goals).save(saved);
        when(goals.findEffective(7, today, today)).thenReturn(List.of(saved));
        assertEquals(input, nutritionService.goals(7, today).goals());
        nutritionService.saveGoals(7, new Goals(BigDecimal.ONE, null, null, max));
        assertEquals(today, nutritionService.saveGoals(7, new Goals(null, null, null, null)).effectiveFrom());
        for (var value : List.of(BigDecimal.ZERO, BigDecimal.ONE.negate(), BigDecimal.valueOf(100000),
                new BigDecimal("0.01"))) {
            assertThrows(FoodSelectionException.class,
                    () -> nutritionService.saveGoals(7, new Goals(value, null, null, null)));
            assertThrows(FoodSelectionException.class,
                    () -> nutritionService.saveGoals(7, new Goals(null, value, null, null)));
            assertThrows(FoodSelectionException.class,
                    () -> nutritionService.saveGoals(7, new Goals(null, null, value, null)));
            assertThrows(FoodSelectionException.class,
                    () -> nutritionService.saveGoals(7, new Goals(null, null, null, value)));
        }
        assertThrows(FoodSelectionException.class, () -> nutritionService.saveGoals(0, input));
        assertThrows(FoodSelectionException.class, () -> nutritionService.saveGoals(8, input));
        assertThrows(FoodSelectionException.class, () -> nutritionService.saveGoals(7, null));
        when(users.findCurrentVersion(8)).thenReturn(null);
        assertThrows(FoodSelectionException.class, () -> nutritionService.goals(8, MONDAY));
        verify(goals, never()).findEffective(8, MONDAY, MONDAY);
        assertThrows(FoodSelectionException.class, () -> nutritionService.goals(7, today.plusDays(1)));
        assertThrows(FoodSelectionException.class, () -> nutritionService.summary(-1, Period.DAY, MONDAY));
        assertThrows(FoodSelectionException.class, () -> nutritionService.summary(7, null, MONDAY));
        assertThrows(FoodSelectionException.class, () -> nutritionService.summary(7, Period.DAY, null));
        verify(goals, times(3)).save(any());
        verify(invalidationService, times(3)).goals(7, today);
        verifyNoInteractions(meals, nutrients);
    }

    /**
     * 数値を持つ架空の保存小計を作る。
     *
     * @param date
     *     食事日
     * @param code
     *     成分コード
     * @param unit
     *     単位
     * @param scale
     *     表示桁
     * @param count
     *     明細数
     * @param value
     *     未丸めの小計
     * @return 取得行
     */
    private DailyNutrientSum amount(LocalDate date, String code, String unit, int scale, int count, String value) {
        return new DailyNutrientSum(date, code, code, unit, scale, "VALUE", count, new BigDecimal(value));
    }
}
