package jp.co.ha.business.api.healthinfoapp.response;

import java.util.Objects;

/**
 * 食品分類一覧取得の結果をdataに格納して返す。
 *
 * @version 1.0.0
 */
public final class FoodCategoryListApiResponse extends DataApiResponse<FoodCategoryList> {

    /**
     * 食品分類一覧取得の処理結果を設定するための応答を作る。
     */
    public FoodCategoryListApiResponse() {
    }

    /**
     * 食品分類一覧取得の正常応答を作る。
     *
     * @param data
     *     出典と食品分類一覧
     */
    public FoodCategoryListApiResponse(FoodCategoryList data) {
        super(Objects.requireNonNull(data));
    }
}
