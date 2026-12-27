package jp.co.ha.db.entity;

import java.time.LocalDate;

/**
 * 食事の入力と更新世代を保持し、登録時に採番を受け取る。
 *
 * @version 1.0.0
 */
public class Meal {

    /** 食事ID */
    private Long mealId;
    /** 認証済みの一般利用者ID */
    private final long seqUserId;
    /** 食事日 */
    private final LocalDate date;
    /** 食事区分 */
    private final String mealType;
    /** メモ。未入力時はnull */
    private final String memo;
    /** 更新世代 */
    private final long revision;

    /**
     * 保存対象を組み立てる。
     *
     * @param mealId
     *     食事ID
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param date
     *     食事日
     * @param mealType
     *     食事区分
     * @param memo
     *     メモ。未入力時はnull
     * @param revision
     *     更新世代
     */
    public Meal(Long mealId, long seqUserId, LocalDate date, String mealType, String memo, long revision) {
        this.mealId = mealId;
        this.seqUserId = seqUserId;
        this.date = date;
        this.mealType = mealType;
        this.memo = memo;
        this.revision = revision;
    }

    /**
     * JDBCが返した採番値を設定する。
     *
     * @param mealId
     *     食事ID
     */
    public void setMealId(Long mealId) {
        this.mealId = mealId;
    }

    /**
     * 食事IDを返す。
     *
     * @return 食事ID
     */
    public Long getMealId() {
        return mealId;
    }

    /**
     * 認証済みの一般利用者IDを返す。
     *
     * @return 認証済みの一般利用者ID
     */
    public long getSeqUserId() {
        return seqUserId;
    }

    /**
     * 食事日を返す。
     *
     * @return 食事日
     */
    public LocalDate getDate() {
        return date;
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
     * メモを返す。
     *
     * @return メモ。未入力時はnull
     */
    public String getMemo() {
        return memo;
    }

    /**
     * 更新世代を返す。
     *
     * @return 更新世代
     */
    public long getRevision() {
        return revision;
    }
}
