package jp.co.ha.business.api.healthinfoapp.response;

import java.util.Objects;

/**
 * よく利用する食品一覧取得の結果をdataに格納して返す。
 *
 * @version 1.0.0
 */
public final class FavoriteFoodListApiResponse extends DataApiResponse<FavoritePage> {

    /**
     * よく利用する食品一覧取得の処理結果を設定するための応答を作る。
     */
    public FavoriteFoodListApiResponse() {
    }

    /**
     * よく利用する食品一覧取得の正常応答を作る。
     *
     * @param data
     *     よく利用する食品の一覧
     */
    public FavoriteFoodListApiResponse(FavoritePage data) {
        super(Objects.requireNonNull(data));
    }
}
