package jp.co.ha.business.api.healthinfoapp.response;

import java.util.Objects;

import jp.co.ha.business.workout.dto.WorkoutPage;

/**
 * 運動記録一覧取得の結果をdataに格納して返す。
 *
 * @version 1.0.0
 */
public final class WorkoutListApiResponse extends DataApiResponse<WorkoutPage> {

    /**
     * 運動記録一覧取得の処理結果を設定するための応答を作る。
     */
    public WorkoutListApiResponse() {
    }

    /**
     * 運動記録一覧取得の正常応答を作る。
     *
     * @param data
     *     本人の運動実績の一覧
     */
    public WorkoutListApiResponse(WorkoutPage data) {
        super(Objects.requireNonNull(data));
    }
}
