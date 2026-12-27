package jp.co.ha.business.api.healthinfoapp.response;

import java.util.Objects;

/**
 * よく利用する食品登録の結果をdataに格納して返す。
 *
 * @version 1.0.0
 */
public final class FavoriteFoodRegistApiResponse extends DataApiResponse<FavoriteRegistration> {

    /**
     * よく利用する食品登録の処理結果を設定するための応答を作る。
     */
    public FavoriteFoodRegistApiResponse() {
    }

    /**
     * よく利用する食品登録の正常応答を作る。
     *
     * @param data
     *     よく利用する食品の登録結果
     */
    public FavoriteFoodRegistApiResponse(FavoriteRegistration data) {
        super(Objects.requireNonNull(data));
    }
}
