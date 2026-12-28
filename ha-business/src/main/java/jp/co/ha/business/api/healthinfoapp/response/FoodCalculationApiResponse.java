package jp.co.ha.business.api.healthinfoapp.response;

import java.util.Objects;

/**
 * 食品の重量換算の結果をdataに格納して返す。
 *
 * @version 1.0.0
 */
public final class FoodCalculationApiResponse extends DataApiResponse<FoodCalculation> {

    /**
     * 食品の重量換算の処理結果を設定するための応答を作る。
     */
    public FoodCalculationApiResponse() {
    }

    /**
     * 食品の重量換算の正常応答を作る。
     *
     * @param data
     *     重量換算した成分値と出典
     */
    public FoodCalculationApiResponse(FoodCalculation data) {
        super(Objects.requireNonNull(data));
    }
}
