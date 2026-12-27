package jp.co.ha.business.api.healthinfoapp.response;

import java.util.Objects;

/**
 * 食品詳細取得の結果をdataに格納して返す。
 *
 * @version 1.0.0
 */
public final class FoodReferenceApiResponse extends DataApiResponse<FoodDetail> {

    /**
     * 食品詳細取得の処理結果を設定するための応答を作る。
     */
    public FoodReferenceApiResponse() {
    }

    /**
     * 食品詳細取得の正常応答を作る。
     *
     * @param data
     *     食品の詳細と基準量当たりの成分値
     */
    public FoodReferenceApiResponse(FoodDetail data) {
        super(Objects.requireNonNull(data));
    }
}
