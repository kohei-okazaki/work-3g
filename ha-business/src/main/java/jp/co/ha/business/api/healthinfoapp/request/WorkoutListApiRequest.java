package jp.co.ha.business.api.healthinfoapp.request;

import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.web.form.BaseApiRequest;

/**
 * 運動記録一覧取得に使用する要求項目を保持する。
 *
 * @version 1.0.0
 */
public final class WorkoutListApiRequest extends BaseAppApiRequest implements BaseApiRequest {

    /** 絞り込む運動種目ID。未指定の場合はnull */
    @JsonProperty("exercise_id")
    private Long exerciseId;
    /** 先頭を0とするページ番号 */
    @JsonProperty("page")
    private int page;

    /**
     * 絞り込む運動種目IDを返す。
     *
     * @return 絞り込む運動種目ID。未指定の場合はnull
     */
    public Long getExerciseId() {
        return exerciseId;
    }

    /**
     * 絞り込む運動種目IDを設定する。
     *
     * @param exerciseId
     *     絞り込む運動種目ID。未指定の場合はnull
     */
    public void setExerciseId(Long exerciseId) {
        this.exerciseId = exerciseId;
    }

    /**
     * 先頭を0とするページ番号を返す。
     *
     * @return 先頭を0とするページ番号
     */
    public int getPage() {
        return page;
    }

    /**
     * 先頭を0とするページ番号を設定する。
     *
     * @param page
     *     先頭を0とするページ番号
     */
    public void setPage(int page) {
        this.page = page;
    }
}
