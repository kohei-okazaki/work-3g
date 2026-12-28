package jp.co.ha.db.dto;

import java.math.BigDecimal;

/**
 * 食事明細を保存時の分類・基準重量とともに読み取る。
 *
 * @param mealId
 *     食事ID
 * @param detailId
 *     明細ID
 * @param foodNo
 *     食品番号
 * @param foodName
 *     食品名
 * @param cookingState
 *     調理状態。記載がなければnull
 * @param weightG
 *     可食部の重量（g）
 * @param categoryCode
 *     食品群コード
 * @param categoryName
 *     食品群名
 * @param baseWeightG
 *     基準重量（g）
 * @param source
 *     登録時の出典
 * @version 1.0.0
 */
public record MealItem(long mealId, long detailId, String foodNo, String foodName,
        String cookingState, BigDecimal weightG, String categoryCode, String categoryName,
        BigDecimal baseWeightG, FoodCitation source) {
}
