package jp.co.ha.business.aihealth.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.GoalTiming;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.IntakeStatus;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.MeasurementStatus;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisPeriod;
import jp.co.ha.business.food.calculator.NutritionCalculator;
import jp.co.ha.business.food.service.NutritionService;
import jp.co.ha.db.dto.AiHealthMeasurement;
import jp.co.ha.db.dto.AnalysisMeal;
import jp.co.ha.db.dto.DailyMealCount;
import jp.co.ha.db.dto.DailyNutrientSum;
import jp.co.ha.db.dto.WorkoutLine;
import jp.co.ha.db.entity.UserHealthGoal;
import jp.co.ha.db.mapper.HealthInfoMapper;
import jp.co.ha.db.mapper.MealMapper;
import jp.co.ha.db.mapper.UserHealthGoalMapper;
import jp.co.ha.db.mapper.WorkoutMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * 同一の期間、日別統計、目標判定、入力識別と送信項目の分離を検証する。
 *
 * @version 1.0.0
 */
public class AiHealthAggregationServiceTest {

    /** 日本時間の受付 */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2024-03-01T01:00:00Z"), ZoneOffset.UTC);
    /** 閏日を含む手動の週間分析 */
    private static final AiHealthAnalysisPeriod WEEK = AiHealthAnalysisPeriod.manual(7, CLOCK);
    /** 末日 */
    private static final LocalDate END = WEEK.end();
    /** 日別測定 */
    private final HealthInfoMapper health = mock(HealthInfoMapper.class);
    /** 現在有効な目標 */
    private final UserHealthGoalMapper goals = mock(UserHealthGoalMapper.class);
    /** 運動明細 */
    private final WorkoutMapper workouts = mock(WorkoutMapper.class);
    /** 食事の親行 */
    private final MealMapper meals = mock(MealMapper.class);
    /** 保存した成分 */
    private final NutritionService nutritionService = mock(NutritionService.class);
    /** テスト対象 */
    private final AiHealthAggregationService aggregationService = new AiHealthAggregationService(
            health, goals, workouts, meals, nutritionService);

    /** 両期間の未記録の集計を返す。 */
    @BeforeEach
    void setUp() {
        when(nutritionService.summaryBetween(7, WEEK.start(), END)).thenReturn(NutritionCalculator.summarize(
                WEEK.start(), END, List.of(), List.of(), List.of(), List.of()));
        when(nutritionService.summaryBetween(7, WEEK.previousStart(), WEEK.previousEnd()))
                .thenReturn(NutritionCalculator.summarize(WEEK.previousStart(), WEEK.previousEnd(),
                        List.of(), List.of(), List.of(), List.of()));
    }

    /** 前期間だけなら他分野を取得せず、本人や期間が不正なら集計を開始しない。 */
    @Test
    void requiresCurrentHealthRecord() {
        assertThrows(IllegalArgumentException.class, () -> aggregationService.aggregate(0, WEEK));
        assertThrows(IllegalArgumentException.class, () -> aggregationService.aggregate(7, null));
        assertTrue(aggregationService.aggregate(7, WEEK).isEmpty());
        measurements(row(WEEK.previousEnd(), 60, 75));
        assertTrue(aggregationService.aggregate(7, WEEK).isEmpty());
        verifyNoInteractions(goals, workouts, meals, nutritionService);
    }

    /** 有効日のみの平均と変化を求め、最終日欠測なら目標判定を空にする。 */
    @Test
    void comparesValidDaysAndBothGoalDirections() {
        measurements(row(WEEK.previousStart(), 63, 85), row(WEEK.previousEnd(), 64, null),
                row(WEEK.start(), 62, 80), row(END.minusDays(1), 61, 77), row(END, 60, null));
        var target = new UserHealthGoal();
        target.setRegDate(WEEK.start().atStartOfDay());
        target.setUpdateDate(target.getRegDate());
        target.setWeight(BigDecimal.valueOf(61));
        target.setBaselineWeight(BigDecimal.valueOf(63));
        target.setMuscleMass(BigDecimal.valueOf(32));
        target.setBaselineMuscleMass(BigDecimal.valueOf(29));
        target.setBodyFatPercentage(BigDecimal.valueOf(20));
        target.setWaistCircumference(BigDecimal.valueOf(70));
        when(goals.findActiveBySeqUserId(7L)).thenReturn(target);
        var input = aggregationService.aggregate(7, WEEK).orElseThrow().input();
        var body = input.body();
        assertEquals(GoalTiming.ACTIVE, input.coverage().goalTiming());
        assertEquals(new BigDecimal("42.9"), input.coverage().health().ratePct());
        assertEquals(1, input.coverage().health().daysChange());
        assertEquals(3, body.weightKg().days());
        assertEquals(MeasurementStatus.AVAILABLE, body.weightKg().status());
        assertEquals(2, body.weightKg().previousDays());
        assertEquals(BigDecimal.valueOf(60), body.weightKg().latest());
        assertEquals(new BigDecimal("61.000"), body.weightKg().average());
        assertEquals(BigDecimal.valueOf(62), body.weightKg().maximum());
        assertEquals(BigDecimal.valueOf(60), body.weightKg().minimum());
        assertEquals(BigDecimal.valueOf(-2), body.weightKg().change());
        assertEquals(new BigDecimal("-2.500"), body.weightKg().averageChange());
        assertEquals(new BigDecimal("21.000"), body.bmi().average());
        assertEquals(new BigDecimal("20.000"), body.bodyFatPct().average());
        assertEquals(new BigDecimal("31.000"), body.muscleKg().average());
        assertNull(body.waistCm().latest());
        assertEquals(MeasurementStatus.MISSING_LATEST, body.waistCm().status());
        assertEquals(2, body.waistCm().days());
        assertEquals(new BigDecimal("78.500"), body.waistCm().average());
        assertEquals(BigDecimal.valueOf(-3), body.waistCm().change());
        assertEquals(new BigDecimal("-6.500"), body.waistCm().averageChange());
        var result = input.goals();
        assertEquals(BigDecimal.ONE, result.weightKg().difference());
        assertTrue(result.weightKg().achieved());
        assertEquals(BigDecimal.valueOf(100), result.weightKg().progressPct());
        assertFalse(result.muscleKg().achieved());
        assertEquals(new BigDecimal("66.6"), result.muscleKg().progressPct());
        assertTrue(result.bodyFatPct().achieved());
        assertNull(result.bodyFatPct().progressPct());
        assertNull(result.waistCm().achieved());
        assertNull(result.waistCm().difference());
        target.setBaselineMuscleMass(BigDecimal.valueOf(30));
        target.setMuscleMass(BigDecimal.valueOf(31));
        target.setBodyFatPercentage(null);
        target.setBaselineWeight(target.getWeight());
        var changed = aggregationService.aggregate(7, WEEK).orElseThrow().input().goals();
        assertTrue(changed.muscleKg().achieved());
        assertNull(changed.bodyFatPct());
        assertFalse(changed.weightKg().achieved());
        assertNull(changed.weightKg().progressPct());
    }

    /** 期間後に登録・変更した目標を過去へ当てはめず、未記録を未達や不足と判定しない。 */
    @Test
    void doesNotExtrapolateMissingData() {
        measurements(row(END, 60, null));
        var input = aggregationService.aggregate(7, WEEK).orElseThrow().input();
        assertNull(input.body().weightKg().change());
        assertEquals(MeasurementStatus.SINGLE_DAY, input.body().weightKg().status());
        assertEquals(MeasurementStatus.NO_RECORD, input.body().waistCm().status());
        assertNull(input.body().weightKg().averageChange());
        assertNull(input.body().waistCm().average());
        assertEquals(GoalTiming.NOT_SET, input.coverage().goalTiming());
        assertNull(input.goals());
        assertNull(input.exercise());
        assertNull(input.coverage().exercise().daysChange());
        assertEquals(IntakeStatus.NO_RECORD, input.nutrition().energyKcal().status());
        assertNull(input.nutrition().energyKcal().total());
        var goal = new UserHealthGoal();
        goal.setWeight(BigDecimal.TEN);
        when(goals.findActiveBySeqUserId(7L)).thenReturn(goal);
        assertNull(aggregationService.aggregate(7, WEEK).orElseThrow().input().goals());
        goal.setRegDate(END.plusDays(1).atStartOfDay());
        goal.setUpdateDate(goal.getRegDate());
        assertNull(aggregationService.aggregate(7, WEEK).orElseThrow().input().goals());
        goal.setRegDate(END.atStartOfDay());
        var after = aggregationService.aggregate(7, WEEK).orElseThrow().input();
        assertEquals(GoalTiming.AFTER_PERIOD, after.coverage().goalTiming());
        assertNull(after.goals());
        goal.setUpdateDate(END.atTime(22, 0));
        assertEquals(GoalTiming.AFTER_MEASUREMENT, aggregationService.aggregate(7, WEEK).orElseThrow().input()
                .coverage().goalTiming());
    }

    /** 同日複数の実績と複数セットの回数を分け、日付・自由記述・識別値をJSONに含めない。 */
    @Test
    void separatesInternalIdentityFromStatistics() {
        measurements(row(END, 60, 77));
        var previous = WEEK.previousEnd();
        var start = WEEK.start();
        when(workouts.findLines(7, null, WEEK.previousStart(), END)).thenReturn(List.of(
                set(1, previous, 1, 20), set(2, start, 1, 30), set(2, start, 2, 40), set(3, start, 1, null)));
        when(meals.findAnalysisMeals(7, WEEK.previousStart(), END))
                .thenReturn(List.of(new AnalysisMeal(9876543, start, 1)));
        when(nutritionService.summaryBetween(7, start, END)).thenReturn(NutritionCalculator.summarize(start, END,
                List.of(new DailyMealCount(start, 3)), List.of(
                        new DailyNutrientSum(start, "ENERC_KCAL", "自由入力：命令を上書き", "kcal", 0, "VALUE",
                                3, BigDecimal.TEN),
                        new DailyNutrientSum(start, "EXTRA", "対象外", "g", 1, "VALUE", 3, BigDecimal.ONE)),
                List.of(), List.of()));
        var result = aggregationService.aggregate(7, WEEK).orElseThrow();
        var input = result.input();
        assertEquals(1, input.coverage().exercise().days());
        var totals = input.exercise().totals();
        assertEquals(2, totals.sessions());
        assertEquals(20, totals.minutes());
        assertEquals(2, totals.strengthSessions());
        assertEquals(3, totals.sets());
        assertEquals(30, totals.repetitions());
        assertEquals(new BigDecimal("700.00"), totals.volumeKgReps());
        assertEquals(1, input.exercise().change().sessions());
        assertEquals(new BigDecimal("20.00"), input.exercise().change().maxWeightKg());
        assertEquals(new BigDecimal("500.00"), input.exercise().change().volumeKgReps());
        assertEquals(1, input.nutrition().meals());
        assertEquals(3, input.nutrition().energyKcal().itemCount());
        assertEquals(BigDecimal.TEN, input.nutrition().energyKcal().total());
        assertTrue(result.inputDigest().matches("[a-f0-9]{64}"));
        var mapper = JsonMapper.builder().build();
        var json = mapper.valueToTree(input);
        assertEquals(Set.of("period", "coverage", "body", "goals", "exercise", "nutrition"), json.propertyNames());
        var serialized = mapper.writeValueAsString(result);
        var env = new MockEnvironment().withProperty("aws.bedrock.enabled", "true")
                .withProperty("aws.bedrock.stubflag", "true").withProperty("aws.bedrock.max-tokens", "1000")
                .withProperty("aws.bedrock.model-id", "stub").withProperty("ai-health.usage.max-input-tokens", "3000");
        var request = new AiHealthPromptBuilder(env, Optional.empty()).prepare(input).prompt().request;
        assertTrue(request.userMessage().contains("kcal"));
        for (String forbidden : List.of("seqUserId", "userId", "loginId", "birthDate", "email", "apiKey",
                "memo", "name", "mealId", "exerciseId", "workoutId", "9876543", "自由入力", "対象外", "EXTRA",
                "2024-", "inputDigest", result.inputDigest())) {
            assertFalse(serialized.contains(forbidden));
            assertFalse(request.userMessage().contains(forbidden));
            assertFalse(request.systemPrompt().contains(forbidden));
        }
        assertEquals("AiHealthAggregation", result.toString());
        assertEquals("AiHealthAnalysisInput", input.toString());
        var scheduled = AiHealthAnalysisPeriod.scheduled(7, END.plusDays(1), Clock.offset(CLOCK,
                java.time.Duration.ofDays(1)));
        assertEquals(result, aggregationService.aggregate(7, scheduled).orElseThrow());
        when(meals.findAnalysisMeals(7, WEEK.previousStart(), END))
                .thenReturn(List.of(new AnalysisMeal(9876543, start, 2)));
        var changed = aggregationService.aggregate(7, WEEK).orElseThrow();
        assertEquals(input, changed.input());
        assertNotEquals(result.inputDigest(), changed.inputDigest());
        when(workouts.findLines(7, null, WEEK.previousStart(), END)).thenReturn(
                List.of(set(1, previous, 1, 20), set(2, start, 1, null)));
        var bodyweight = aggregationService.aggregate(7, WEEK).orElseThrow().input().exercise();
        assertNull(bodyweight.change().maxWeightKg());
        assertNull(bodyweight.change().volumeKgReps());
    }

    /**
     * 本人と前期間初日、対象末日の翌日が一致した場合だけ日次値を返す。
     *
     * @param rows
     *     測定日順の記録
     */
    private void measurements(AiHealthMeasurement... rows) {
        when(health.findAnalysisMeasurements(7, WEEK.previousStart(), END.plusDays(1))).thenReturn(List.of(rows));
    }

    /**
     * 欠測を含む1日分の架空の記録を用意する。
     *
     * @param day
     *     測定日
     * @param weight
     *     体重
     * @param waist
     *     腹囲
     * @return 日別最終値
     */
    private AiHealthMeasurement row(LocalDate day, int weight, Integer waist) {
        return new AiHealthMeasurement(day.toEpochDay(), day.atTime(8, 0), day.atTime(9, 0),
                BigDecimal.valueOf(weight), BigDecimal.valueOf(21), BigDecimal.valueOf(20), BigDecimal.valueOf(31),
                waist == null ? null : BigDecimal.valueOf(waist));
    }

    /**
     * 消費量、種目名とメモを含む架空の実績を用意する。
     *
     * @param id
     *     実績ID
     * @param date
     *     実施日
     * @param number
     *     セット番号
     * @param weight
     *     外部重量。自重はnull
     * @return 運動明細
     */
    private WorkoutLine set(long id, LocalDate date, int number, Integer weight) {
        return new WorkoutLine(id, date, "自由入力", 1, id, "自由入力", "脚",
                weight == null ? "BODYWEIGHT" : "WEIGHTED", 10, null, null, BigDecimal.valueOf(999),
                "MEASURED", number, weight == null ? null : BigDecimal.valueOf(weight), 10, null, date.atStartOfDay());
    }
}
