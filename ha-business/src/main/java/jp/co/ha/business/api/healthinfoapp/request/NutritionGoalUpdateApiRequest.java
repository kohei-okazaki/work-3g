package jp.co.ha.business.api.healthinfoapp.request;

import jp.co.ha.business.food.dto.NutritionTargets.Goals;
import jp.co.ha.common.log.annotation.Mask;
import jp.co.ha.common.web.form.BaseApiRequest;

/**
 * 栄養摂取目標更新に使用する要求項目を保持する。
 *
 * @version 1.0.0
 */
public final class NutritionGoalUpdateApiRequest extends BaseAppApiRequest implements BaseApiRequest {

    /** 登録または解除する摂取目標 */
    @Mask
    private Goals goals;

    /**
     * 登録または解除する摂取目標を返す。
     *
     * @return 登録または解除する摂取目標
     */
    public Goals getGoals() {
        return goals;
    }

    /**
     * 登録または解除する摂取目標を設定する。
     *
     * @param goals
     *     登録または解除する摂取目標
     */
    public void setGoals(Goals goals) {
        this.goals = goals;
    }
}
