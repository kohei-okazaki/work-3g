package jp.co.ha.business.api.healthinfoapp.response;

import java.util.List;

import jp.co.ha.business.food.dto.FoodCatalog.Food;
import jp.co.ha.business.food.dto.FoodCatalog.Nutrient;

/**
 * 食品の基本情報と可食部100g当たりの成分値。
 *
 * @param source
 *     参照版と出典
 * @param food
 *     食品の基本情報
 * @param refuseRate
 *     廃棄率
 * @param remarks
 *     備考。未設定の場合はnull
 * @param nutrients
 *     基準量の成分値
 * @version 1.0.0
 */
public record FoodDetail(FoodSource source, Food food, int refuseRate, String remarks,
        List<Nutrient> nutrients) {

    /**
     * 参照時点の成分値を固定する。
     *
     * @param source
     *     参照版と出典
     * @param food
     *     食品の基本情報
     * @param refuseRate
     *     廃棄率
     * @param remarks
     *     備考。未設定の場合はnull
     * @param nutrients
     *     基準量の成分値
     */
    public FoodDetail {
        nutrients = List.copyOf(nutrients);
    }
}
