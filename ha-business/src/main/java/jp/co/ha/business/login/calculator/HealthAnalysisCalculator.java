package jp.co.ha.business.login.calculator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.function.Function;

import jp.co.ha.business.login.dto.AnalysisPeriod;
import jp.co.ha.business.login.dto.HealthAnalysis.Point;
import jp.co.ha.business.login.dto.HealthAnalysis.Statistics;
import jp.co.ha.business.login.dto.HealthAnalysis;
import jp.co.ha.db.dto.DailyMeasurement;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.UserHealthGoal;

/**
 * 登録日の最終値を等しく扱い、欠測日を補完せずに期間統計と目標進捗を計算する。
 *
 * @version 1.0.0
 */
public final class HealthAnalysisCalculator {

    /** 割合の百分率換算値 */
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    /** 計算にはインスタンスを必要としない。 */
    private HealthAnalysisCalculator() {
    }

    /**
     * 表示期間の統計と、表示期間に依存しない最新記録の比較を求める。
     *
     * @param period
     *     表示期間
     * @param rows
     *     比較期間を含む日別の実測値
     * @param latest
     *     本人の最新記録
     * @param goal
     *     現在の目標。未設定時はnull
     * @return 健康情報の分析結果
     */
    public static HealthAnalysis calculate(AnalysisPeriod period, List<DailyMeasurement> rows,
            HealthInfo latest, UserHealthGoal goal) {
        TreeMap<LocalDate, DailyMeasurement> daily = new TreeMap<>();
        rows.forEach(row -> daily.put(row.date(), row));
        var current = daily.subMap(period.start(), true, period.end(), true).values();
        var previous = daily.subMap(period.start().minusDays(period.days()), period.start()).values();
        BigDecimal target = goal == null ? null : goal.getWeight();
        var points = current.stream().map(row -> new Point(row.date(), row.weight(), row.bmi(),
                target == null ? null : target.subtract(row.weight()),
                movingAverage(daily, row.date(), 7), movingAverage(daily, row.date(), 30))).toList();

        LocalDate date = latest.getHealthInfoRegDate().toLocalDate();
        LocalDate monday = date.with(DayOfWeek.MONDAY);
        LocalDate first = date.withDayOfMonth(1);
        BigDecimal weight = latest.getWeight();
        BigDecimal baseline = goal == null ? null : goal.getBaselineWeight();
        boolean achieved = achieved(weight, target, baseline);
        BigDecimal progress = progress(weight, target, baseline);
        return new HealthAnalysis(points, statistics(current, previous, DailyMeasurement::weight),
                statistics(current, previous, DailyMeasurement::bmi),
                BigDecimal.valueOf(points.size()).multiply(HUNDRED)
                        .divide(BigDecimal.valueOf(period.days()), 1, RoundingMode.HALF_UP),
                change(weight, daily.subMap(monday.minusWeeks(1), true, monday, false)),
                change(weight, daily.subMap(first.minusMonths(1), true, first, false)), achieved, progress);
    }

    /**
     * 目標設定時からの増減方向を考慮し、基準がないときは一致で判定する。
     *
     * @param value
     *     最新値
     * @param target
     *     目標
     * @param baseline
     *     設定時の測定値
     * @return 目標に到達した場合はtrue
     */
    public static boolean achieved(BigDecimal value, BigDecimal target, BigDecimal baseline) {
        return value != null && target != null && (value.compareTo(target) == 0
                || baseline != null && target.compareTo(baseline) * value.compareTo(target) > 0);
    }

    /**
     * 増量・減量とも基準から目標までの進捗率を0〜100%に収める。
     *
     * @param value
     *     最新値
     * @param target
     *     目標
     * @param baseline
     *     設定時の測定値
     * @return 小数1桁で切り捨てた進捗率。算出できない場合はnull
     */
    public static BigDecimal progress(BigDecimal value, BigDecimal target, BigDecimal baseline) {
        if (value == null || target == null || baseline == null || target.compareTo(baseline) == 0) {
            return null;
        }
        return value.subtract(baseline).multiply(HUNDRED)
                .divide(target.subtract(baseline), 1, RoundingMode.DOWN).max(BigDecimal.ZERO).min(HUNDRED);
    }

    /**
     * 各期間で測定された日だけを使って平均と変化を計算する。
     *
     * @param values
     *     対象期間の有効値（日付昇順）
     * @param previous
     *     直前の同日数の有効値
     * @return 小数3桁の平均と平均との差、最大・最小・変化量
     */
    public static Statistics statistics(List<BigDecimal> values, List<BigDecimal> previous) {
        if (values.isEmpty()) {
            return new Statistics(null, null, null, null, null);
        }
        BigDecimal total = values.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal count = BigDecimal.valueOf(values.size());
        BigDecimal delta = null;
        if (!previous.isEmpty()) {
            BigDecimal previousTotal = previous.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal previousCount = BigDecimal.valueOf(previous.size());
            delta = total.multiply(previousCount).subtract(previousTotal.multiply(count))
                    .divide(count.multiply(previousCount), 3, RoundingMode.HALF_UP);
        }
        return new Statistics(total.divide(count, 3, RoundingMode.HALF_UP),
                values.stream().max(BigDecimal::compareTo).orElseThrow(),
                values.stream().min(BigDecimal::compareTo).orElseThrow(),
                values.size() == 1 ? null : values.getLast().subtract(values.getFirst()), delta);
    }

    /**
     * 比較期間内の最後の登録との差を求める。
     *
     * @param weight
     *     最新体重
     * @param values
     *     前週または前月の記録
     * @return 体重差。比較できなければnull
     */
    private static BigDecimal change(BigDecimal weight, NavigableMap<LocalDate, DailyMeasurement> values) {
        return values.isEmpty() ? null : weight.subtract(values.lastEntry().getValue().weight());
    }

    /**
     * 当日を含む暦日窓の登録日だけで体重を平均する。
     *
     * @param daily
     *     日次値
     * @param date
     *     登録日
     * @param days
     *     窓の日数
     * @return 移動平均
     */
    private static BigDecimal movingAverage(NavigableMap<LocalDate, DailyMeasurement> daily,
            LocalDate date, int days) {
        var window = daily.subMap(date.minusDays(days - 1L), true, date, true).values();
        return window.stream().map(DailyMeasurement::weight).reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(window.size()), 3, RoundingMode.HALF_UP);
    }

    /**
     * 平均差は双方の合計と件数から求め、丸めを最後の一度だけにする。
     *
     * @param current
     *     表示期間の記録
     * @param previous
     *     直前の同日数の記録
     * @param metric
     *     集計対象の抽出処理
     * @return 指標の統計
     */
    private static Statistics statistics(Collection<DailyMeasurement> current,
            Collection<DailyMeasurement> previous, Function<DailyMeasurement, BigDecimal> metric) {
        return statistics(current.stream().map(metric).toList(), previous.stream().map(metric).toList());
    }
}
