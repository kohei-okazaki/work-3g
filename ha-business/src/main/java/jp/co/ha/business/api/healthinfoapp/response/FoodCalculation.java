package jp.co.ha.business.api.healthinfoapp.response;

import java.math.BigDecimal;
import java.util.List;

import jp.co.ha.business.food.dto.FoodCatalog.Food;
import jp.co.ha.business.food.dto.FoodCatalog.Nutrient;

/**
 * 食品の基準量と指定した重量の成分値。
 *
 * @param source
 *     参照版と出典
 * @param food
 *     食品の基本情報
 * @param weightG
 *     可食部の重量（g）
 * @param baseNutrients
 *     基準量の成分値
 * @param nutrients
 *     換算後の成分値
 * @version 1.0.0
 */
public record FoodCalculation(FoodSource source, Food food, BigDecimal weightG, List<Nutrient> baseNutrients,
        List<Nutrient> nutrients) {

    /**
     * 同じ参照版で取得した基準量と換算後の成分を固定する。
     *
     * @param source
     *     参照版と出典
     * @param food
     *     食品の基本情報
     * @param weightG
     *     可食部の重量（g）
     * @param baseNutrients
     *     基準量の成分値
     * @param nutrients
     *     換算後の成分値
     */
    public FoodCalculation {
        baseNutrients = List.copyOf(baseNutrients);
        nutrients = List.copyOf(nutrients);
    }
}
