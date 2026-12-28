package jp.co.ha.business.api.healthinfoapp.request;

import jp.co.ha.business.food.dto.MealRecord.Input;
import jp.co.ha.common.log.annotation.Mask;
import jp.co.ha.common.web.form.BaseApiRequest;

/**
 * 食事登録に使用する要求項目を保持する。
 *
 * @version 1.0.0
 */
public final class MealRegistApiRequest extends BaseAppApiRequest implements BaseApiRequest {

    /** 食事日・食事区分・メモと明細 */
    @Mask
    private Input meal;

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
