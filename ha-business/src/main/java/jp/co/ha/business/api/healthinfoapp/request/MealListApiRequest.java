package jp.co.ha.business.api.healthinfoapp.request;

import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.web.form.BaseApiRequest;

/**
 * 食事履歴一覧取得に使用する要求項目を保持する。
 *
 * @version 1.0.0
 */
public final class MealListApiRequest extends BaseAppApiRequest implements BaseApiRequest {

    /** 履歴の開始日 */
    @JsonProperty("from")
    private LocalDate from;
    /** 履歴の終了日 */
    @JsonProperty("to")
    private LocalDate to;
    /** 絞り込む食事区分。未指定の場合はnull */
    @JsonProperty("meal_type")
    private String mealType;
    /** 先頭を0とするページ番号 */
    @JsonProperty("page")
    private int page;

    /**
     * 履歴の開始日を返す。
     *
     * @return 履歴の開始日
     */
    public LocalDate getFrom() {
        return from;
    }

    /**
     * 履歴の開始日を設定する。
     *
     * @param from
     *     履歴の開始日
     */
    public void setFrom(LocalDate from) {
        this.from = from;
    }

    /**
     * 履歴の終了日を返す。
     *
     * @return 履歴の終了日
     */
    public LocalDate getTo() {
        return to;
    }

    /**
     * 履歴の終了日を設定する。
     *
     * @param to
     *     履歴の終了日
     */
    public void setTo(LocalDate to) {
        this.to = to;
    }

    /**
     * 絞り込む食事区分を返す。
     *
     * @return 絞り込む食事区分。未指定の場合はnull
     */
    public String getMealType() {
        return mealType;
    }

    /**
     * 絞り込む食事区分を設定する。
     *
     * @param mealType
     *     絞り込む食事区分。未指定の場合はnull
     */
    public void setMealType(String mealType) {
        this.mealType = mealType;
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
