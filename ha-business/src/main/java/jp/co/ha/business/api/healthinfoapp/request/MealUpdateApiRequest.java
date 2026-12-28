package jp.co.ha.business.api.healthinfoapp.request;

import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.business.food.dto.MealRecord.Input;
import jp.co.ha.common.log.annotation.Mask;
import jp.co.ha.common.web.form.BaseApiRequest;

/**
 * 食事更新に使用する要求項目を保持する。
 *
 * @version 1.0.0
 */
public final class MealUpdateApiRequest extends BaseAppApiRequest implements BaseApiRequest {

    /** 対象の食事ID */
    @JsonProperty("meal_id")
    private long mealId;
    /** 更新前の食事の世代 */
    @JsonProperty("revision")
    private long revision;
    /** 食事日・食事区分・メモと明細 */
    @Mask
    private Input meal;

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

    /**
     * 食事日・食事区分・メモと明細を返す。
     *
     * @return 食事日・食事区分・メモと明細
     */
    public Input getMeal() {
        return meal;
    }

    /**
     * 食事日・食事区分・メモと明細を設定する。
     *
     * @param meal
     *     食事日・食事区分・メモと明細
     */
    public void setMeal(Input meal) {
        this.meal = meal;
    }
}
