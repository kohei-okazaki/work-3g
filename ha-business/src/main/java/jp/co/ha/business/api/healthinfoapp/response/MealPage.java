package jp.co.ha.business.api.healthinfoapp.response;

import java.time.LocalDate;
import java.util.List;

import jp.co.ha.business.food.dto.MealRecord.Total;

/**
 * 食事履歴の一覧。
 *
 * @param items
 *     食事の概要
 * @param page
 *     先頭を0とするページ番号
 * @param hasNext
 *     次のページがあるか
 * @version 1.0.0
 */
public record MealPage(List<Summary> items, int page, boolean hasNext) {

    /**
     * 検索時の食事履歴と表示順を固定する。
     *
     * @param items
     *     食事の概要
     * @param page
     *     先頭を0とするページ番号
     * @param hasNext
     *     次のページがあるか
     */
    public MealPage {
        items = List.copyOf(items);
    }

    /**
     * メモや明細を含まない一覧用の食事情報。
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
     * @param foodNames
     *     登録時の食品名の一覧
     * @version 1.0.0
     */
    public record Summary(Long mealId, long revision, LocalDate date, String mealType, List<Total> totals,
            List<FoodSource> sources, List<String> foodNames) {

        /**
         * 食事の集計値とその出典、食品名を固定する。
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
         * @param foodNames
         *     登録時の食品名の一覧
         */
        public Summary {
            totals = List.copyOf(totals);
            sources = List.copyOf(sources);
            foodNames = List.copyOf(foodNames);
        }
    }
}
