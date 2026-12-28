package jp.co.ha.db.dto;

import java.math.BigDecimal;

/**
 * 登録時の名称と現在のマスタの選択候補を保持する。
 *
 * @param foodNo
 *     食品番号
 * @param registeredName
 *     登録時の食品名
 * @param foodName
 *     食品名
 * @param cookingState
 *     調理状態。記載がなければnull
 * @param categoryCode
 *     食品群コード
 * @param categoryName
 *     食品群名
 * @param baseWeightG
 *     基準重量（g）
 * @version 1.0.0
 */
public record FavoriteFoodItem(String foodNo, String registeredName, String foodName, String cookingState,
        String categoryCode, String categoryName, BigDecimal baseWeightG) {
}
