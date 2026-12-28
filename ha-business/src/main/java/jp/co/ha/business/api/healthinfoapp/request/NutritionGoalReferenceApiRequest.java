package jp.co.ha.business.api.healthinfoapp.request;

import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.web.form.BaseApiRequest;

/**
 * 栄養摂取目標取得に使用する要求項目を保持する。
 *
 * @version 1.0.0
 */
public final class NutritionGoalReferenceApiRequest extends BaseAppApiRequest implements BaseApiRequest {

    /** 目標の適用日。未指定の場合は当日 */
    @JsonProperty("date")
    private LocalDate date;

    /**
     * 目標の適用日を返す。
     *
     * @return 目標の適用日。未指定の場合は当日
     */
    public LocalDate getDate() {
        return date;
    }

    /**
     * 目標の適用日を設定する。
     *
     * @param date
     *     目標の適用日。未指定の場合は当日
     */
    public void setDate(LocalDate date) {
        this.date = date;
    }
}
