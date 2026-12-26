package jp.co.ha.business.food.dto;

import java.util.Map;

/**
 * 承認済みの原表から得た公開判定用の期待値。新版ごとに呼び出し側で切り替える。
 *
 * @param categoryCounts
 *     群コード別の食品数
 * @param units
 *     成分コードと単位
 * @param statusCounts
 *     値の状態別の出現数。出現しない状態は含めない
 * @version 1.0.0
 */
public record FoodImportCheck(Map<String, Long> categoryCounts, Map<String, String> units,
        Map<String, Long> statusCounts) {

    /**
     * 登録中に判定基準が変更されないように保持する。
     *
     * @param categoryCounts
     *     群別の食品数
     * @param units
     *     成分ごとの単位
     * @param statusCounts
     *     状態別の出現数
     */
    public FoodImportCheck {
        categoryCounts = Map.copyOf(categoryCounts);
        units = Map.copyOf(units);
        statusCounts = Map.copyOf(statusCounts);
    }
}
