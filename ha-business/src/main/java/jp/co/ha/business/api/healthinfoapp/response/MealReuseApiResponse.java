package jp.co.ha.business.api.healthinfoapp.response;

import java.util.Objects;

/**
 * 食事再利用の結果をdataに格納して返す。
 *
 * @version 1.0.0
 */
public final class MealReuseApiResponse extends DataApiResponse<MealDraft> {

    /**
     * 食事再利用の処理結果を設定するための応答を作る。
     */
    public MealReuseApiResponse() {
    }

    /**
     * 食事再利用の正常応答を作る。
     *
     * @param data
     *     現在のマスタで再計算した下書き
     */
    public MealReuseApiResponse(MealDraft data) {
        super(Objects.requireNonNull(data));
    }
}
