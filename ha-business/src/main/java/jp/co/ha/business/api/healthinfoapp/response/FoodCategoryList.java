package jp.co.ha.business.api.healthinfoapp.response;

import java.util.List;

/**
 * 公開版の食品分類一覧。
 *
 * @param source
 *     参照版と出典
 * @param categories
 *     選択可能な食品分類
 * @version 1.0.0
 */
public record FoodCategoryList(FoodSource source, List<Category> categories) {

    /**
     * 選択可能な分類と表示順を固定する。
     *
     * @param source
     *     参照版と出典
     * @param categories
     *     選択可能な食品分類
     */
    public FoodCategoryList {
        categories = List.copyOf(categories);
    }

    /**
     * 食品の検索に使用する分類。
     *
     * @param categoryCode
     *     分類コード
     * @param categoryName
     *     分類名
     * @version 1.0.0
     */
    public record Category(String categoryCode, String categoryName) {
    }
}
