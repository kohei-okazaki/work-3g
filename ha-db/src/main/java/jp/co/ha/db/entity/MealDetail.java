package jp.co.ha.db.entity;

import java.math.BigDecimal;

/**
 * 入力順の食品と保存時の重量を保持し、明細の採番を受け取る。
 *
 * @version 1.0.0
 */
public class MealDetail {

    /** 明細ID */
    private Long detailId;
    /** 食事ID */
    private final long mealId;
    /** 表示順 */
    private final int displayOrder;
    /** 食品成分表の版ID */
    private final long versionId;
    /** 食品番号 */
    private final String foodNo;
    /** 食品名 */
    private final String foodName;
    /** 調理状態。記載がなければnull */
    private final String cookingState;
    /** 可食部の重量（g） */
    private final BigDecimal weightG;

    /**
     * 保存対象を組み立てる。
     *
     * @param detailId
     *     明細ID
     * @param mealId
     *     食事ID
     * @param displayOrder
     *     表示順
     * @param versionId
     *     食品成分表の版ID
     * @param foodNo
     *     食品番号
     * @param foodName
     *     食品名
     * @param cookingState
     *     調理状態。記載がなければnull
     * @param weightG
     *     可食部の重量（g）
     */
    public MealDetail(Long detailId, long mealId, int displayOrder, long versionId, String foodNo,
            String foodName, String cookingState, BigDecimal weightG) {
        this.detailId = detailId;
        this.mealId = mealId;
        this.displayOrder = displayOrder;
        this.versionId = versionId;
        this.foodNo = foodNo;
        this.foodName = foodName;
        this.cookingState = cookingState;
        this.weightG = weightG;
    }

    /**
     * JDBCが返した採番値を設定する。
     *
     * @param detailId
     *     明細ID
     */
    public void setDetailId(Long detailId) {
        this.detailId = detailId;
    }

    /**
     * 明細IDを返す。
     *
     * @return 明細ID
     */
    public Long getDetailId() {
        return detailId;
    }

    /**
     * 食事IDを返す。
     *
     * @return 食事ID
     */
    public long getMealId() {
        return mealId;
    }

    /**
     * 表示順を返す。
     *
     * @return 表示順
     */
    public int getDisplayOrder() {
        return displayOrder;
    }

    /**
     * 食品成分表の版IDを返す。
     *
     * @return 食品成分表の版ID
     */
    public long getVersionId() {
        return versionId;
    }

    /**
     * 食品番号を返す。
     *
     * @return 食品番号
     */
    public String getFoodNo() {
        return foodNo;
    }

    /**
     * 食品名を返す。
     *
     * @return 食品名
     */
    public String getFoodName() {
        return foodName;
    }

    /**
     * 調理状態を返す。
     *
     * @return 調理状態。記載がなければnull
     */
    public String getCookingState() {
        return cookingState;
    }

    /**
     * 可食部の重量（g）を返す。
     *
     * @return 可食部の重量（g）
     */
    public BigDecimal getWeightG() {
        return weightG;
    }
}
