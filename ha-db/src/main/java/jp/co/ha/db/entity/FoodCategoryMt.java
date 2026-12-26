package jp.co.ha.db.entity;

/**
 * 版ごとの食品分類を表す。
 *
 * @param versionId
 *     成分表版ID
 * @param categoryCode
 *     先頭ゼロを含む群コード
 * @param categoryName
 *     食品群名
 * @version 1.0.0
 */
public record FoodCategoryMt(
        Long versionId, String categoryCode, String categoryName) {
}
