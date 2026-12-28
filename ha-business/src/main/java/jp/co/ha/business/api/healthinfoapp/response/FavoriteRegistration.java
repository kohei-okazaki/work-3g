package jp.co.ha.business.api.healthinfoapp.response;

/**
 * よく利用する食品の登録結果。
 *
 * @param foodNo
 *     食品番号
 * @param registered
 *     登録済みか
 * @version 1.0.0
 */
public record FavoriteRegistration(String foodNo, boolean registered) {
}
