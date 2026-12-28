package jp.co.ha.business.api.healthinfoapp.response;

import java.util.Objects;

import jp.co.ha.business.food.dto.NutritionTargets;

/**
 * 栄養摂取目標取得の結果をdataに格納して返す。
 *
 * @version 1.0.0
 */
public final class NutritionGoalReferenceApiResponse extends DataApiResponse<NutritionTargets> {

    /**
     * 栄養摂取目標取得の処理結果を設定するための応答を作る。
     */
    public NutritionGoalReferenceApiResponse() {
    }

    /**
     * 栄養摂取目標取得の正常応答を作る。
     *
     * @param data
     *     指定日に適用される摂取目標
     */
    public NutritionGoalReferenceApiResponse(NutritionTargets data) {
        super(Objects.requireNonNull(data));
    }
}
