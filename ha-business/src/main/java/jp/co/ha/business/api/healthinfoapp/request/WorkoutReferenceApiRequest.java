package jp.co.ha.business.api.healthinfoapp.request;

import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.web.form.BaseApiRequest;

/**
 * 運動記録照会に使用する要求項目を保持する。
 *
 * @version 1.0.0
 */
public final class WorkoutReferenceApiRequest extends BaseAppApiRequest implements BaseApiRequest {

    /** 対象の運動実績ID */
    @JsonProperty("workout_id")
    private long workoutId;

    /**
     * 対象の運動実績IDを返す。
     *
     * @return 対象の運動実績ID
     */
    public long getWorkoutId() {
        return workoutId;
    }

    /**
     * 対象の運動実績IDを設定する。
     *
     * @param workoutId
     *     対象の運動実績ID
     */
    public void setWorkoutId(long workoutId) {
        this.workoutId = workoutId;
    }
}
