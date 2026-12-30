package jp.co.ha.business.aihealth.service;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.aihealth.calculator.AiHealthCalculator;
import jp.co.ha.business.aihealth.calculator.AiHealthInputDigest;
import jp.co.ha.business.aihealth.calculator.AiNutritionCalculator;
import jp.co.ha.business.aihealth.dto.AiHealthAggregation;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Coverage;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.GoalTiming;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisPeriod;
import jp.co.ha.business.food.service.NutritionService;
import jp.co.ha.db.dto.WorkoutLine;
import jp.co.ha.db.mapper.HealthInfoMapper;
import jp.co.ha.db.mapper.MealMapper;
import jp.co.ha.db.mapper.UserHealthGoalMapper;
import jp.co.ha.db.mapper.WorkoutMapper;

/**
 * DashboardとBatchの共通集計。本人の記録を一つの読取取引で照合し、推論を行わず統計を返す。
 *
 * @version 1.0.0
 */
@Service
public class AiHealthAggregationService {

    /** 本人の日別最終測定 */
    private final HealthInfoMapper healthInfoMapper;
    /** 有効な健康目標 */
    private final UserHealthGoalMapper userHealthGoalMapper;
    /** 運動実績とセット */
    private final WorkoutMapper workoutMapper;
    /** 食数と更新世代 */
    private final MealMapper mealMapper;
    /** 登録時の栄養成分と日別目標の計算 */
    private final NutritionService nutritionService;

    /**
     * 集計元を受け取る。目標はエンティティのデバッグ出力を伴わないMapperから読み取る。
     *
     * @param healthInfoMapper
     *     健康情報
     * @param userHealthGoalMapper
     *     健康目標
     * @param workoutMapper
     *     運動実績
     * @param mealMapper
     *     食事
     * @param nutritionService
     *     栄養集計
     */
    AiHealthAggregationService(HealthInfoMapper healthInfoMapper, UserHealthGoalMapper userHealthGoalMapper,
            WorkoutMapper workoutMapper, MealMapper mealMapper, NutritionService nutritionService) {
        this.healthInfoMapper = healthInfoMapper;
        this.userHealthGoalMapper = userHealthGoalMapper;
        this.workoutMapper = workoutMapper;
        this.mealMapper = mealMapper;
        this.nutritionService = nutritionService;
    }

    /**
     * 対象期間に最低1日の健康情報がある場合だけ、他の分野と合わせて集計する。
     *
     * @param seqUserId
     *     呼出元が本人確認・同意確認を済ませた一般利用者ID
     * @param period
     *     確定済みの分析期間
     * @return 送信用統計と内部の入力識別値。対象期間に健康情報がない場合は空
     * @throws IllegalArgumentException
     *     利用者IDまたは期間が不正な場合
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Optional<AiHealthAggregation> aggregate(long seqUserId, AiHealthAnalysisPeriod period) {
        if (seqUserId <= 0 || period == null) {
            throw new IllegalArgumentException("分析対象が不正です。");
        }
        var start = period.start();
        var end = period.end();
        var measurements = healthInfoMapper.findAnalysisMeasurements(seqUserId, period.previousStart(), end.plusDays(1));
        var health = measurements.stream().collect(Collectors.partitioningBy(r -> !r.measuredAt().toLocalDate().isBefore(start)));
        var current = health.get(true);
        if (current.isEmpty()) {
            return Optional.empty();
        }

        var body = AiHealthCalculator.body(current, health.get(false));
        var goal = userHealthGoalMapper.findActiveBySeqUserId(seqUserId);
        var timing = AiHealthCalculator.timing(goal, end, current.getLast().measuredAt());
        var applicable = timing == GoalTiming.AFTER_PERIOD ? null : goal;

        var lines = workoutMapper.findLines(seqUserId, null, period.previousStart(), end);
        var workouts = lines.stream().collect(Collectors.partitioningBy(r -> !r.date().isBefore(start)));
        var meals = mealMapper.findAnalysisMeals(seqUserId, period.previousStart(), end);
        int mealCount = Math.toIntExact(meals.stream().filter(m -> !m.mealDate().isBefore(start)).count());
        var intake = nutritionService.summaryBetween(seqUserId, start, end);
        var previousIntake = nutritionService.summaryBetween(seqUserId, period.previousStart(), period.previousEnd());

        var coverage = new Coverage(
                AiHealthCalculator.records(current.size(), health.get(false).size(), period.days()),
                AiHealthCalculator.records(days(workouts.get(true)), days(workouts.get(false)), period.days()),
                AiHealthCalculator.records(intake.recordedDays(), previousIntake.recordedDays(), period.days()), timing);
        var input = new AiHealthAnalysisInput(period.days(), coverage, body, AiHealthCalculator.goals(body, applicable),
                AiHealthCalculator.exercise(workouts.get(true), workouts.get(false)),
                AiNutritionCalculator.calculate(intake, previousIntake, mealCount, meals.size() - mealCount));
        var digest = AiHealthInputDigest.calculate(period, measurements, applicable, timing, lines, meals,
                previousIntake, intake);
        return Optional.of(new AiHealthAggregation(input, digest));
    }

    /**
     * 同日複数の運動を1日と数える。
     *
     * @param lines
     *     運動明細
     * @return 実施日数
     */
    private static int days(List<WorkoutLine> lines) {
        return Math.toIntExact(lines.stream().map(WorkoutLine::date).distinct().count());
    }
}
