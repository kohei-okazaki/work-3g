package jp.co.ha.business.api.healthinfoapp.response;

import java.util.Objects;

/**
 * 栄養情報集計の結果をdataに格納して返す。
 *
 * @version 1.0.0
 */
public final class NutritionSummaryApiResponse extends DataApiResponse<NutritionSummaryData> {

    /**
     * 栄養情報集計の処理結果を設定するための応答を作る。
     */
    public NutritionSummaryApiResponse() {
    }

    /**
     * 栄養情報集計の正常応答を作る。
     *
     * @param data
     *     指定期間の集計と日別推移
     */
    public NutritionSummaryApiResponse(NutritionSummaryData data) {
        super(Objects.requireNonNull(data));
    }
}
