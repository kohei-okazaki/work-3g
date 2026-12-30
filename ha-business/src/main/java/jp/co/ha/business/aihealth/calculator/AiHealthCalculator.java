package jp.co.ha.business.aihealth.calculator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Body;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Exercise;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Goal;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.GoalTiming;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Goals;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.MeasurementStatus;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Metric;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Records;
import jp.co.ha.business.login.calculator.HealthAnalysisCalculator;
import jp.co.ha.business.workout.calculator.WorkoutCalculator;
import jp.co.ha.business.workout.dto.WorkoutTotals;
import jp.co.ha.db.dto.AiHealthMeasurement;
import jp.co.ha.db.dto.WorkoutLine;
import jp.co.ha.db.entity.UserHealthGoal;

/**
 * 有効日を指標別に数え、期間内の測定と運動を直前の同日数と比較する。
 *
 * @version 1.0.0
 */
public final class AiHealthCalculator {

    /** 計算処理は状態を共有しない。 */
    private AiHealthCalculator() {
    }

    /**
     * 記録日がない分野では前期間差を算出しない。
     *
     * @param days
     *     記録日数
     * @param previousDays
     *     前期間の記録日数
     * @param periodDays
     *     期間の日数
     * @return 記録率と比較に使える日数
     */
    public static Records records(int days, int previousDays, int periodDays) {
        var rate = BigDecimal.valueOf(days * 100L).divide(BigDecimal.valueOf(periodDays), 1, RoundingMode.HALF_UP);
        return new Records(days, rate, previousDays, days == 0 || previousDays == 0 ? null : days - previousDays);
    }

    /**
     * 全指標の最新値は同じ最終記録から取得する。
     *
     * @param current
     *     対象期間の測定日昇順の記録（1日以上）
     * @param previous
     *     前期間の日別記録
     * @return 有効日数と統計
     */
    public static Body body(List<AiHealthMeasurement> current, List<AiHealthMeasurement> previous) {
        return new Body(metric(current, previous, AiHealthMeasurement::weight, true),
                metric(current, previous, AiHealthMeasurement::bmi, false),
                metric(current, previous, AiHealthMeasurement::bodyFatPercentage, false),
                metric(current, previous, AiHealthMeasurement::muscleMass, false),
                metric(current, previous, AiHealthMeasurement::waistCircumference, false));
    }

    /**
     * 現在有効な行の登録・更新が期間末より後なら、過去の目標を推定しない。
     *
     * @param goal
     *     有効な健康目標。未設定はnull
     * @param end
     *     対象期間末日
     * @param measuredAt
     *     最終測定日時
     * @return 適用時点
     */
    public static GoalTiming timing(UserHealthGoal goal, LocalDate end, LocalDateTime measuredAt) {
        if (goal == null) {
            return GoalTiming.NOT_SET;
        }
        if (goal.getRegDate() == null || goal.getUpdateDate() == null
                || goal.getRegDate().toLocalDate().isAfter(end) || goal.getUpdateDate().toLocalDate().isAfter(end)) {
            return GoalTiming.AFTER_PERIOD;
        }
        return goal.getRegDate().isAfter(measuredAt) || goal.getUpdateDate().isAfter(measuredAt)
                ? GoalTiming.AFTER_MEASUREMENT : GoalTiming.ACTIVE;
    }

    /**
     * 体重・体組成に同じ達成判定を使う。
     *
     * @param body
     *     対象期間の統計
     * @param targets
     *     比較可能な健康目標。なければnull
     * @return 設定済みの項目の評価。目標なしはnull
     */
    public static Goals goals(Body body, UserHealthGoal targets) {
        if (targets == null) {
            return null;
        }
        return new Goals(goal(body.weightKg(), targets.getWeight(), targets.getBaselineWeight()),
                goal(body.bodyFatPct(), targets.getBodyFatPercentage(), targets.getBaselineBodyFatPercentage()),
                goal(body.muscleKg(), targets.getMuscleMass(), targets.getBaselineMuscleMass()),
                goal(body.waistCm(), targets.getWaistCircumference(), targets.getBaselineWaistCircumference()));
    }

    /**
     * 双方の記録がある実施量だけを比較する。
     *
     * @param current
     *     対象期間の運動明細
     * @param previous
     *     前期間の運動明細
     * @return 実績と差分。未記録はnull
     */
    public static Exercise exercise(List<WorkoutLine> current, List<WorkoutLine> previous) {
        var now = WorkoutCalculator.summarize(current);
        if (now == null) {
            return null;
        }
        var before = WorkoutCalculator.summarize(previous);
        return new Exercise(now, before == null ? null : new WorkoutTotals(
                now.sessions() - before.sessions(), now.minutes() - before.minutes(),
                now.strengthSessions() - before.strengthSessions(), now.sets() - before.sets(),
                now.repetitions() - before.repetitions(), difference(now.maxWeightKg(), before.maxWeightKg()),
                difference(now.volumeKgReps(), before.volumeKgReps())));
    }

    /**
     * 統計の分母からだけ未測定日を除き、最新日の欠測を補わない。
     *
     * @param current
     *     対象期間の記録
     * @param previous
     *     前期間の記録
     * @param field
     *     測定項目
     * @param includeRange
     *     最大値・最小値も返す場合はtrue
     * @return 測定値の要約
     */
    private static Metric metric(List<AiHealthMeasurement> current, List<AiHealthMeasurement> previous,
            Function<AiHealthMeasurement, BigDecimal> field, boolean includeRange) {
        var values = current.stream().map(field).filter(Objects::nonNull).toList();
        var before = previous.stream().map(field).filter(Objects::nonNull).toList();
        var stats = HealthAnalysisCalculator.statistics(values, before);
        var latest = field.apply(current.getLast());
        var status = values.isEmpty() ? MeasurementStatus.NO_RECORD
                : latest == null ? MeasurementStatus.MISSING_LATEST
                : values.size() == 1 ? MeasurementStatus.SINGLE_DAY : MeasurementStatus.AVAILABLE;
        return new Metric(status, values.size(), before.size(), latest, stats.average(),
                stats.change(), stats.previousChange(), includeRange ? stats.maximum() : null,
                includeRange ? stats.minimum() : null);
    }

    /**
     * 未測定は未達扱いにせず、設定値だけを返す。
     *
     * @param metric
     *     対象の測定項目
     * @param target
     *     目標値
     * @param baseline
     *     設定時基準
     * @return 目標との差と判定。目標なしはnull
     */
    private static Goal goal(Metric metric, BigDecimal target, BigDecimal baseline) {
        if (target == null) {
            return null;
        }
        var latest = metric.latest();
        return new Goal(target, baseline, latest == null ? null : target.subtract(latest),
                latest == null ? null : HealthAnalysisCalculator.achieved(latest, target, baseline),
                HealthAnalysisCalculator.progress(latest, target, baseline));
    }

    /**
     * 自重だけの期間には使用重量を補わない。
     *
     * @param current
     *     今回の外部重量または負荷量
     * @param previous
     *     前回の同じ項目
     * @return 差分。片方が不明ならnull
     */
    private static BigDecimal difference(BigDecimal current, BigDecimal previous) {
        return current == null || previous == null ? null : current.subtract(previous);
    }
}
