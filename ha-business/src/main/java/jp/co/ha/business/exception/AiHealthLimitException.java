package jp.co.ha.business.exception;

import jp.co.ha.common.exception.BaseRuntimeException;

/**
 * AI健康分析で上限到達を検知し、受付を取り消して再確認の時期を伝える。
 *
 * @version 1.0.0
 */
public final class AiHealthLimitException extends BaseRuntimeException {

    /** シリアルバージョンUID */
    private static final long serialVersionUID = 1L;
    /** 月間予算の超過か */
    private final boolean monthly;

    /**
     * 金額や利用者情報を含めず、上限の種類だけを保持する。
     *
     * @param monthly
     *     月間予算の場合はtrue、日次回数の場合はfalse
     */
    public AiHealthLimitException(boolean monthly) {
        super(monthly ? BusinessErrorCode.AI_HEALTH_MONTHLY_BUDGET : BusinessErrorCode.AI_HEALTH_DAILY_LIMIT,
                monthly ? "月間予算を確保できません" : "利用枠または試行の更新条件が一致しません");
        this.monthly = monthly;
    }

    @Override
    public String getMessage() {
        return getDetail();
    }

    /**
     * 適用された上限の期間を返す。
     *
     * @return 月間予算の場合はtrue
     */
    public boolean monthly() {
        return monthly;
    }
}
