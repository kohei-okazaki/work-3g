package jp.co.ha.business.food.dto;

import java.util.List;

import jp.co.ha.db.entity.FoodCategoryMt;
import jp.co.ha.db.entity.FoodMt;
import jp.co.ha.db.entity.FoodNutritionMt;
import jp.co.ha.db.entity.NutrientMt;

/**
 * 同じ版のマスタ行を保持する。登録時には分割でき、分析連携では公開済みの全件を渡す。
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
