package jp.co.ha.business.food.dto;

import java.util.List;

import jp.co.ha.db.dto.FoodNutrient;
import jp.co.ha.db.dto.FoodVersionInfo;
import jp.co.ha.db.entity.FoodMt;

/**
 * 同一の公開実績がある版から取得した食品、出典、成分の組。
 *
 * @param version
 *     出典と取込元
 * @param food
 *     版内の食品
 * @param nutrients
 *     表示順の成分
 * @version 1.0.0
 */
public record FoodDetail(FoodVersionInfo version, FoodMt food, List<FoodNutrient> nutrients) {

    /**
     * 取得時の成分を保持する。
     *
     * @param version
     *     出典と取込元
     * @param food
     *     食品
     * @param nutrients
     *     表示順の成分
     */
    public FoodDetail {
        nutrients = List.copyOf(nutrients);
    }
}
