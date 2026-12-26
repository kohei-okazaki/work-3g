package jp.co.ha.db.entity;

import java.math.BigDecimal;

/**
 * 版内の食品と可食部基準、原文の注記を保持する。
 *
 * @param versionId
 *     成分表版ID
 * @param foodNo
 *     先頭ゼロを含む食品番号
 * @param categoryCode
 *     先頭ゼロを含む群コード
 * @param indexNo
 *     枝番を含む索引番号
 * @param foodName
 *     原文の食品名
 * @param searchName
 *     検索用の正規化済み食品名
 * @param cookingState
 *     調理状態。未分類は未指定
 * @param baseWeightG
 *     可食部基準重量（g）
 * @param refuseRate
 *     廃棄率（%）
 * @param remarks
 *     原文の備考。省略可
 * @version 1.0.0
 */
public record FoodMt(
        Long versionId, String foodNo, String categoryCode, String indexNo, String foodName,
        String searchName, String cookingState, BigDecimal baseWeightG, int refuseRate,
        String remarks) {
}
