package jp.co.ha.business.api.healthinfoapp.response;

import java.time.LocalDate;
import java.util.List;

import jp.co.ha.business.food.dto.MealRecord.Item;
import jp.co.ha.business.food.dto.MealRecord.Total;

/**
 * 登録時の食事内容と成分の明細。
 *
 * @param mealId
 *     食事ID
 * @param revision
 *     更新世代
 * @param date
 *     食事日
 * @param mealType
 *     食事区分
 * @param totals
 *     食事全体の成分合計
 * @param sources
 *     登録時に参照した版の出典
 * @param memo
 *     メモ。未設定の場合はnull
 * @param items
 *     食事の明細
 * @version 1.0.0
 */
public record MealDetail(Long mealId, long revision, LocalDate date, String mealType, List<Total> totals,
        List<FoodSource> sources, String memo, List<Item> items) {

    /**
     * 同じ更新世代の合計・出典・明細を固定する。
     *
     * @param mealId
     *     食事ID
     * @param revision
     *     更新世代
     * @param date
     *     食事日
     * @param mealType
     *     食事区分
     * @param totals
     *     食事全体の成分合計
     * @param sources
     *     登録時に参照した版の出典
     * @param memo
     *     メモ。未設定の場合はnull
     * @param items
     *     食事の明細
     */
    public MealDetail {
        totals = List.copyOf(totals);
        sources = List.copyOf(sources);
        items = List.copyOf(items);
    }
}
