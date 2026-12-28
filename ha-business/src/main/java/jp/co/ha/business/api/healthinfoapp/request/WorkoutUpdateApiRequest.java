package jp.co.ha.business.api.healthinfoapp.request;

import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.business.workout.dto.WorkoutInput;
import jp.co.ha.common.log.annotation.Mask;
import jp.co.ha.common.web.form.BaseApiRequest;

/**
 * 運動記録更新に使用する要求項目を保持する。
 *
 * @version 1.0.0
 */
public final class WorkoutUpdateApiRequest extends BaseAppApiRequest implements BaseApiRequest {

    /** 対象の運動実績ID */
    @JsonProperty("workout_id")
    private long workoutId;
    /** 日付と種目の明細を含む運動記録 */
    @Mask
    private WorkoutInput workout;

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

    /**
     * 日付と種目の明細を含む運動記録を返す。
     *
     * @return 日付と種目の明細を含む運動記録
     */
    public WorkoutInput getWorkout() {
        return workout;
    }

    /**
     * 日付と種目の明細を含む運動記録を設定する。
     *
     * @param workout
     *     日付と種目の明細を含む運動記録
     */
    public void setWorkout(WorkoutInput workout) {
        this.workout = workout;
    }
}
