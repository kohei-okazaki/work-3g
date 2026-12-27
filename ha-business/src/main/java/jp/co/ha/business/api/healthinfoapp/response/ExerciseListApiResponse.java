package jp.co.ha.business.api.healthinfoapp.response;

import java.util.List;

import jp.co.ha.db.dto.ExerciseDefinition;

/**
 * 運動種目一覧取得の結果をdataに格納して返す。
 *
 * @version 1.0.0
 */
public final class ExerciseListApiResponse extends DataApiResponse<List<ExerciseDefinition>> {

    /**
     * 運動種目一覧取得の処理結果を設定するための応答を作る。
     */
    public ExerciseListApiResponse() {
    }

    /**
     * 運動種目一覧取得の正常応答を作る。
     *
     * @param data
     *     選択可能な種目の一覧
     */
    public ExerciseListApiResponse(List<ExerciseDefinition> data) {
        setData(data);
    }

    @Override
    public void setData(List<ExerciseDefinition> data) {
        super.setData(List.copyOf(data));
    }
}
