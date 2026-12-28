package jp.co.ha.business.api.healthinfoapp.response;

import java.util.Objects;

import jp.co.ha.business.food.dto.NutritionTargets;

/**
 * 栄養摂取目標更新の結果をdataに格納して返す。
 *
 * @version 1.0.0
 */
public final class NutritionGoalUpdateApiResponse extends DataApiResponse<NutritionTargets> {

    /**
     * 栄養摂取目標更新の処理結果を設定するための応答を作る。
     */
    public NutritionGoalUpdateApiResponse() {
    }

    /**
     * 栄養摂取目標更新の正常応答を作る。
     *
     * @param data
     *     更新後の摂取目標
     */
    public NutritionGoalUpdateApiResponse(NutritionTargets data) {
        super(Objects.requireNonNull(data));
    }
}
