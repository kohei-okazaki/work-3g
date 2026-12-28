package jp.co.ha.db.entity;

/**
 * 本人が登録した食品と登録名を保持する。
 *
 * @param seqUserId
 *     認証済みの一般利用者ID
 * @param foodNo
 *     食品番号
 * @param foodName
 *     登録時の食品名
 * @version 1.0.0
 */
public record FavoriteFood(long seqUserId, String foodNo, String foodName) {
}
