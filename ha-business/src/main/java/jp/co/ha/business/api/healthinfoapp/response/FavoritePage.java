package jp.co.ha.business.api.healthinfoapp.response;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

import jp.co.ha.business.food.dto.FoodCatalog.Food;

/**
 * よく利用する食品の一覧。
 *
 * @param source
 *     参照版と出典
 * @param items
 *     登録済みの食品
 * @param page
 *     先頭を0とするページ番号
 * @param hasNext
 *     次のページがあるか
 * @version 1.0.0
 */
public record FavoritePage(FoodSource source, List<FavoriteFood> items, int page, boolean hasNext) {

    /**
     * 取得した食品の並びを固定する。
     *
     * @param source
     *     参照版と出典
     * @param items
     *     登録済みの食品
     * @param page
     *     先頭を0とするページ番号
     * @param hasNext
     *     次のページがあるか
     */
    public FavoritePage {
        items = List.copyOf(items);
    }

    /**
     * よく利用する食品の登録時の名称と現在の選択可否。
     *
     * @param foodNo
     *     食品番号
     * @param registeredName
     *     登録時の食品名
     * @param available
     *     現行版で選択できるか
     * @param food
     *     選択可能な場合だけ返す現行版の食品情報
     * @version 1.0.0
     */
    public record FavoriteFood(String foodNo, String registeredName, boolean available,
            @JsonInclude(JsonInclude.Include.NON_NULL) Food food) {
    }
}
