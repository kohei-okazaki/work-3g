package jp.co.ha.business.login.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 日次の分析結果。比較対象がない項目はnullとする。
 *
 * @param points
 *     登録日の推移
 * @param weight
 *     体重の統計
 * @param bmi
 *     BMIの統計
 * @param registrationRate
 *     登録率（%）
 * @param weeklyChange
 *     最新体重の前週比
 * @param monthlyChange
 *     最新体重の前月比
 * @param achieved
 *     目標到達の有無
 * @param progress
 *     目標達成率（%）。算出不可ならnull
 * @version 1.0.0
 */
public record HealthAnalysis(List<Point> points, Statistics weight, Statistics bmi, BigDecimal registrationRate,
        BigDecimal weeklyChange, BigDecimal monthlyChange, boolean achieved, BigDecimal progress) {

    /**
     * 集計後に登録日数と推移が食い違わないよう、日次値を変更不能な一覧で保持する。
     *
     * @param points
     *     登録日の推移
     * @param weight
     *     体重の統計
     * @param bmi
     *     BMIの統計
     * @param registrationRate
     *     登録率（%）
     * @param weeklyChange
     *     最新体重の前週比
     * @param monthlyChange
     *     最新体重の前月比
     * @param achieved
     *     目標到達の有無
     * @param progress
     *     目標達成率（%）。算出不可ならnull
     */
    public HealthAnalysis {
        points = List.copyOf(points);
    }

    /**
     * 日ごとの推移と後方移動平均。
     *
     * @param date
     *     登録日
     * @param weight
     *     最終体重
     * @param bmi
     *     最終BMI
     * @param difference
     *     現在の目標から体重を引いた値。未設定時はnull
     * @param average7
     *     7日間の平均体重
     * @param average30
     *     30日間の平均体重
     * @version 1.0.0
     */
    public record Point(LocalDate date, BigDecimal weight, BigDecimal bmi, BigDecimal difference,
            BigDecimal average7, BigDecimal average30) {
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
