package jp.co.ha.business.api.healthinfoapp.request;

import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.web.form.BaseApiRequest;

/**
 * 食事削除に使用する要求項目を保持する。
 *
 * @version 1.0.0
 */
public final class MealDeleteApiRequest extends BaseAppApiRequest implements BaseApiRequest {

    /** 対象の食事ID */
    @JsonProperty("meal_id")
    private long mealId;
    /** 更新前の食事の世代 */
    @JsonProperty("revision")
    private long revision;

    /**
     * 対象の食事IDを返す。
     *
     * @return 対象の食事ID
     */
    public long getMealId() {
        return mealId;
    }

    /**
     * 対象の食事IDを設定する。
     *
     * @param mealId
     *     対象の食事ID
     */
    public void setMealId(long mealId) {
        this.mealId = mealId;
    }

    /**
     * 更新前の食事の世代を返す。
     *
     * @return 更新前の食事の世代
     */
    public long getRevision() {
        return revision;
    }

    /**
     * 更新前の食事の世代を設定する。
     *
     * @param revision
     *     更新前の食事の世代
     */
    public void setRevision(long revision) {
        this.revision = revision;
    }
}
