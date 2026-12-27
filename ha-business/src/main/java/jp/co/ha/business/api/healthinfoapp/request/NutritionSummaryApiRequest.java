package jp.co.ha.business.api.healthinfoapp.request;

import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.business.food.dto.NutritionSummary.Period;
import jp.co.ha.common.web.form.BaseApiRequest;

/**
 * 栄養情報集計に使用する要求項目を保持する。
 *
 * @version 1.0.0
 */
public final class NutritionSummaryApiRequest extends BaseAppApiRequest implements BaseApiRequest {

    /** 集計期間の単位 */
    @JsonProperty("period")
    private Period period;
    /** 対象日 */
    @JsonProperty("date")
    private LocalDate date;

    /**
     * 集計期間の単位を返す。
     *
     * @return 集計期間の単位
     */
    public Period getPeriod() {
        return period;
    }

    /**
     * 集計期間の単位を設定する。
     *
     * @param period
     *     集計期間の単位
     */
    public void setPeriod(Period period) {
        this.period = period;
    }

    /**
     * 対象日を返す。
     *
     * @return 対象日
     */
    public LocalDate getDate() {
        return date;
    }

    /**
     * 対象日を設定する。
     *
     * @param date
     *     対象日
     */
    public void setDate(LocalDate date) {
        this.date = date;
    }
}
