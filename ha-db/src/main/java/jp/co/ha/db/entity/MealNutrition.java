package jp.co.ha.db.entity;

import java.math.BigDecimal;

/**
 * 明細確定時の成分と数値の状態を保持する。
 *
 * @param mealId
 *     食事ID
 * @param detailId
 *     明細ID
 * @param code
 *     成分コード
 * @param name
 *     成分名
 * @param unit
 *     単位
 * @param scale
 *     表示小数桁
 * @param displayOrder
 *     表示順
 * @param baseAmount
 *     登録時の基準値。非数値なら null
 * @param rawValue
 *     原表記。空欄なら null
 * @param value
 *     換算値。数値なしはnull
 * @param status
 *     数値の状態
 * @param noteMark
 *     原表の付記。省略時はnull
 * @param energyUsed
 *     エネルギー計算の採用印
 * @version 1.0.0
 */
public record MealNutrition(long mealId, long detailId, String code, String name, String unit, int scale,
        int displayOrder, BigDecimal baseAmount, String rawValue, BigDecimal value,
        String status, String noteMark, boolean energyUsed) {
}
