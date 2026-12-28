package jp.co.ha.business.api.healthinfoapp.response;

import java.util.Objects;

/**
 * 食事詳細取得の結果をdataに格納して返す。
 *
 * @version 1.0.0
 */
public final class MealReferenceApiResponse extends DataApiResponse<MealDetail> {

    /**
     * 食事詳細取得の処理結果を設定するための応答を作る。
     */
    public MealReferenceApiResponse() {
    }

    /**
     * 食事詳細取得の正常応答を作る。
     *
     * @param data
     *     本人の食事と明細
     */
    public MealReferenceApiResponse(MealDetail data) {
        super(Objects.requireNonNull(data));
    }
}
