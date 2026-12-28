package jp.co.ha.db.dto;

import java.math.BigDecimal;

/**
 * マスタの成分定義と食品別の原表記・基準値を組にする。
 *
 * @param foodNo
 *     複数食品をまとめて照会する際の食品番号
 * @param nutrientCode
 *     成分コード
 * @param nutrientName
 *     成分名
 * @param unit
 *     原表の単位
 * @param displayScale
 *     表示小数桁
 * @param displayOrder
 *     表示順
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
public record FoodNutrient(
        String foodNo, String nutrientCode, String nutrientName, String unit, int displayScale, int displayOrder,
        BigDecimal amount, String rawValue, String valueStatus, String noteMark, boolean energyUsed) {
}
