package jp.co.ha.business.api.healthinfoapp.response;

import java.util.Objects;

/**
 * 食事履歴一覧取得の結果をdataに格納して返す。
 *
 * @version 1.0.0
 */
public final class MealListApiResponse extends DataApiResponse<MealPage> {

    /**
     * 食事履歴一覧取得の処理結果を設定するための応答を作る。
     */
    public MealListApiResponse() {
    }

    /**
     * 食事履歴一覧取得の正常応答を作る。
     *
     * @param data
     *     食事履歴の一覧
     */
    public MealListApiResponse(MealPage data) {
        super(Objects.requireNonNull(data));
    }
}
