package jp.co.ha.db.entity;

import java.math.BigDecimal;

/**
 * 食品と成分の一組について、数値化できない原表記も保持する。
 *
 * @param versionId
 *     成分表版ID
 * @param foodNo
 *     先頭ゼロを含む食品番号
 * @param nutrientCode
 *     成分コード
 * @param amount
 *     基準重量当たりの値。微量・欠損等は未指定
 * @param rawValue
 *     成分欄の原表記。空欄は省略可
 * @param valueStatus
 *     ゼロ・未測定・推定等を区別する状態
 * @param noteMark
 *     原表の付記。省略可
 * @param energyUsed
 *     原表のエネルギー計算への採用印
 * @version 1.0.0
 */
public record FoodNutritionMt(
        Long versionId, String foodNo, String nutrientCode, BigDecimal amount, String rawValue,
        String valueStatus, String noteMark, boolean energyUsed) {
}
