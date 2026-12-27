package jp.co.ha.db.dto;

/**
 * 旧公開版と取込版の食品番号の突合結果。
 *
 * @param previousCount
 *     旧版の食品数
 * @param matchedCount
 *     両版にある食品番号の数
 * @param unchangedCount
 *     食品と成分の内容も一致する食品数
 * @version 1.0.0
 */
public record FoodComparison(int previousCount, int matchedCount, int unchangedCount) {
}
