package jp.co.ha.business.api.healthinfoapp.response;

import java.util.Objects;

/**
 * 食品検索の結果をdataに格納して返す。
 *
 * @version 1.0.0
 */
public final class FoodSearchApiResponse extends DataApiResponse<FoodSearchPage> {

    /**
     * 食品検索の処理結果を設定するための応答を作る。
     */
    public FoodSearchApiResponse() {
    }

    /**
     * 食品検索の正常応答を作る。
     *
     * @param data
     *     出典と食品検索結果
     */
    public FoodSearchApiResponse(FoodSearchPage data) {
        super(Objects.requireNonNull(data));
    }
}
