package jp.co.ha.business.food.dto;

import java.util.List;

import jp.co.ha.db.entity.FoodCategoryMt;
import jp.co.ha.db.entity.FoodMt;
import jp.co.ha.db.entity.FoodNutritionMt;
import jp.co.ha.db.entity.NutrientMt;

/**
 * 一度に確定する未公開版の登録行。定義を先に、食品と明細を複数回に分けて渡せる。
 *
 * @param categories
 *     分類
 * @param nutrients
 *     成分定義
 * @param foods
 *     食品
 * @param values
 *     食品別成分
 * @version 1.0.0
 */
public record FoodChunk(List<FoodCategoryMt> categories, List<NutrientMt> nutrients,
        List<FoodMt> foods, List<FoodNutritionMt> values) {

    /**
     * 検証後の差し替えを防ぐため、各行の一覧を固定する。
     *
     * @param categories
     *     分類
     * @param nutrients
     *     成分定義
     * @param foods
     *     食品
     * @param values
     *     食品別成分
     */
    public FoodChunk {
        categories = List.copyOf(categories);
        nutrients = List.copyOf(nutrients);
        foods = List.copyOf(foods);
        values = List.copyOf(values);
    }
}
