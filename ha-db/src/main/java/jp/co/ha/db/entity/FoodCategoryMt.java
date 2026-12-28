package jp.co.ha.db.entity;

/**
 * 食品分類を表す。
 *
 * @param categoryCode
 *     先頭ゼロを含む群コード
 * @param categoryName
 *     食品群名
 * @version 1.0.0
 */
public record FoodCategoryMt(
        String categoryCode, String categoryName) {
}
