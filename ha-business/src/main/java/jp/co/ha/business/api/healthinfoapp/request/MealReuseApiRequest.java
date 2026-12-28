package jp.co.ha.business.api.healthinfoapp.request;

import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.web.form.BaseApiRequest;

/**
 * 食事再利用に使用する要求項目を保持する。
 *
 * @version 1.0.0
 */
public final class MealReuseApiRequest extends BaseAppApiRequest implements BaseApiRequest {

    /** 対象の食事ID */
    @JsonProperty("meal_id")
    private long mealId;
    /** 対象日 */
    @JsonProperty("date")
    private LocalDate date;
    /** 食事区分 */
    @JsonProperty("meal_type")
    private String mealType;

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

    /**
     * 食事区分を返す。
     *
     * @return 食事区分
     */
    public String getMealType() {
        return mealType;
    }

    /**
     * 食事区分を設定する。
     *
     * @param mealType
     *     食事区分
     */
    public void setMealType(String mealType) {
        this.mealType = mealType;
    }
}
