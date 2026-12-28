package jp.co.ha.business.api.healthinfoapp.response;

import java.time.LocalDate;
import java.util.List;

import jp.co.ha.business.food.dto.NutritionSummary.Day;
import jp.co.ha.business.food.dto.NutritionSummary.Pfc;
import jp.co.ha.business.food.dto.NutritionSummary.Total;

/**
 * 指定期間の摂取量と日別推移の公開項目。
 *
 * @param from
 *     集計開始日
 * @param to
 *     集計終了日
 * @param recordedDays
 *     記録のある日数
 * @param calendarDays
 *     期間内の暦日数
 * @param totals
 *     期間内の成分合計
 * @param pfc
 *     たんぱく質・脂質・炭水化物のエネルギー比率
 * @param days
 *     日別の集計結果
 * @param sources
 *     集計に使用した食品の出典
 * @version 1.0.0
 */
public record NutritionSummaryData(LocalDate from, LocalDate to, int recordedDays, int calendarDays,
        List<Total> totals, Pfc pfc, List<Day> days, List<FoodSource> sources) {

    /**
     * 集計時の合計・日別推移・出典を固定する。
     *
     * @param from
     *     集計開始日
     * @param to
     *     集計終了日
     * @param recordedDays
     *     記録のある日数
     * @param calendarDays
     *     期間内の暦日数
     * @param totals
     *     期間内の成分合計
     * @param pfc
     *     たんぱく質・脂質・炭水化物のエネルギー比率
     * @param days
     *     日別の集計結果
     * @param sources
     *     集計に使用した食品の出典
     */
    public NutritionSummaryData {
        totals = List.copyOf(totals);
        days = List.copyOf(days);
        sources = List.copyOf(sources);
    }
}
