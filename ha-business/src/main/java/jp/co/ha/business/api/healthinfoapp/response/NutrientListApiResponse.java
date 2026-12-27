package jp.co.ha.business.api.healthinfoapp.response;

import java.util.Objects;

/**
 * 栄養素一覧取得の結果をdataに格納して返す。
 *
 * @version 1.0.0
 */
public final class NutrientListApiResponse extends DataApiResponse<NutrientList> {

    /**
     * 栄養素一覧取得の処理結果を設定するための応答を作る。
     */
    public NutrientListApiResponse() {
    }

    /**
     * 栄養素一覧取得の正常応答を作る。
     *
     * @param data
     *     出典と栄養素の定義一覧
     */
    public NutrientListApiResponse(NutrientList data) {
        super(Objects.requireNonNull(data));
    }
}
