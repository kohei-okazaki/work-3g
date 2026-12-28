package jp.co.ha.business.api.healthinfoapp.request;

import jp.co.ha.business.workout.dto.ExerciseInputDefinition;
import jp.co.ha.common.log.annotation.Mask;
import jp.co.ha.common.web.form.BaseApiRequest;

/**
 * 運動種目登録に使用する要求項目を保持する。
 *
 * @version 1.0.0
 */
public final class ExerciseRegistApiRequest extends BaseAppApiRequest implements BaseApiRequest {

    /** 追加する運動種目 */
    @Mask
    private ExerciseInputDefinition exercise;

    /**
     * 追加する運動種目を返す。
     *
     * @return 追加する運動種目
     */
    public ExerciseInputDefinition getExercise() {
        return exercise;
    }

    /**
     * 追加する運動種目を設定する。
     *
     * @param exercise
     *     追加する運動種目
     */
    public void setExercise(ExerciseInputDefinition exercise) {
        this.exercise = exercise;
    }
}
