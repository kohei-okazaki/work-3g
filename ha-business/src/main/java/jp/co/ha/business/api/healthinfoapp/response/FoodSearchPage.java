package jp.co.ha.business.api.healthinfoapp.response;

import java.util.List;

import jp.co.ha.business.food.dto.FoodCatalog.Item;

/**
 * 検索条件に一致した食品の一覧。
 *
 * @param source
 *     参照版と出典
 * @param items
 *     食品と主な栄養成分
 * @param page
 *     先頭を0とするページ番号
 * @param hasNext
 *     次のページがあるか
 * @version 1.0.0
 */
public record FoodSearchPage(FoodSource source, List<Item> items, int page, boolean hasNext) {

    /**
     * 検索時の食品と表示順を固定する。
     *
     * @param source
     *     参照版と出典
     * @param items
     *     食品と主な栄養成分
     * @param page
     *     先頭を0とするページ番号
     * @param hasNext
     *     次のページがあるか
     */
    public FoodSearchPage {
        items = List.copyOf(items);
    }
}
