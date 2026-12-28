package jp.co.ha.business.api.healthinfoapp.response;

import java.util.Objects;

import jp.co.ha.business.workout.dto.WorkoutRecord;

/**
 * 運動記録照会の結果をdataに格納して返す。
 *
 * @version 1.0.0
 */
public final class WorkoutReferenceApiResponse extends DataApiResponse<WorkoutRecord> {

    /**
     * 運動記録照会の処理結果を設定するための応答を作る。
     */
    public WorkoutReferenceApiResponse() {
    }

    /**
     * 運動記録照会の正常応答を作る。
     *
     * @param data
     *     本人の運動実績と明細
     */
    public WorkoutReferenceApiResponse(WorkoutRecord data) {
        super(Objects.requireNonNull(data));
    }
}
