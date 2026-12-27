package jp.co.ha.business.api.healthinfoapp.response;

import java.util.Objects;

import jp.co.ha.business.food.dto.MealRecord.Saved;

/**
 * 食事登録の結果をdataに格納して返す。
 *
 * @version 1.0.0
 */
public final class MealRegistApiResponse extends DataApiResponse<Saved> {

    /**
     * 食事登録の処理結果を設定するための応答を作る。
     */
    public MealRegistApiResponse() {
    }

    /**
     * 食事登録の正常応答を作る。
     *
     * @param data
     *     登録した食事IDと更新世代
     */
    public MealRegistApiResponse(Saved data) {
        super(Objects.requireNonNull(data));
    }
}
