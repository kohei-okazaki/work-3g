package jp.co.ha.business.api.healthinfoapp.request;

import jp.co.ha.business.workout.dto.WorkoutInput;
import jp.co.ha.common.log.annotation.Mask;
import jp.co.ha.common.web.form.BaseApiRequest;

/**
 * 運動記録登録に使用する要求項目を保持する。
 *
 * @version 1.0.0
 */
public final class WorkoutRegistApiRequest extends BaseAppApiRequest implements BaseApiRequest {

    /** 日付と種目の明細を含む運動記録 */
    @Mask
    private WorkoutInput workout;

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
