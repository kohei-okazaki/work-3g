package jp.co.ha.business.api.healthinfoapp.response;

import java.util.Objects;

import jp.co.ha.business.food.dto.MealRecord.Saved;

/**
 * 食事更新の結果をdataに格納して返す。
 *
 * @version 1.0.0
 */
public final class MealUpdateApiResponse extends DataApiResponse<Saved> {

    /**
     * 食事更新の処理結果を設定するための応答を作る。
     */
    public MealUpdateApiResponse() {
    }

    /**
     * 食事更新の正常応答を作る。
     *
     * @param data
     *     更新した食事IDと更新世代
     */
    public MealUpdateApiResponse(Saved data) {
        super(Objects.requireNonNull(data));
    }
}
