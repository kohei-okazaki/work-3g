package jp.co.ha.db.entity;

/**
 * 本人が登録した食品と選択時の版を保持する。
 *
 * @param seqUserId
 *     認証済みの一般利用者ID
 * @param foodNo
 *     食品番号
 * @param versionId
 *     食品成分表の版ID
 * @version 1.0.0
 */
public record FavoriteFood(long seqUserId, String foodNo, long versionId) {
}
