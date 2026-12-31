package jp.co.ha.business.measurement.calculator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * 日別の測定値から期間統計と目標の達成状況を計算する。
 *
 * @version 1.0.0
 */
public final class MeasurementCalculator {

    /** 割合の百分率換算値 */
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    /** 計算にはインスタンスを必要としない。 */
    private MeasurementCalculator() {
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
     * 日次値の要約。算出に必要な登録がない項目はnull。
     *
     * @param average
     *     期間平均
     * @param maximum
     *     最大値
     * @param minimum
     *     最小値
     * @param change
     *     末尾と先頭の差
     * @param previousChange
     *     前期間との平均差
     * @version 1.0.0
     */
    public record Statistics(BigDecimal average, BigDecimal maximum, BigDecimal minimum,
            BigDecimal change, BigDecimal previousChange) {
    }
}
