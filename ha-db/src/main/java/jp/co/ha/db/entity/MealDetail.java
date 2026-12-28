package jp.co.ha.db.entity;

import java.math.BigDecimal;

import jp.co.ha.db.dto.FoodCitation;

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
    /** 食品番号 */
    private final String foodNo;
    /** 食品名 */
    private final String foodName;
    /** 調理状態。記載がなければnull */
    private final String cookingState;
    /** 可食部の重量（g） */
    private final BigDecimal weightG;

    /** 登録時の食品群コード */
    private final String categoryCode;
    /** 登録時の食品群名 */
    private final String categoryName;
    /** 可食部基準重量 */
    private final BigDecimal baseWeightG;
    /** 登録時の出典 */
    private final FoodCitation source;

    /**
     * 保存対象を組み立てる。
     *
     * @param detailId
     *     明細ID
     * @param mealId
     *     食事ID
     * @param displayOrder
     *     表示順
     * @param foodNo
     *     食品番号
     * @param foodName
     *     食品名
     * @param cookingState
     *     調理状態。記載がなければnull
     * @param weightG
     *     可食部の重量（g）
     * @param categoryCode
     *     登録時の食品群コード
     * @param categoryName
     *     登録時の食品群名
     * @param baseWeightG
     *     可食部基準重量
     * @param source
     *     登録時の出典
     */
    public MealDetail(Long detailId, long mealId, int displayOrder, String foodNo,
            String foodName, String cookingState, BigDecimal weightG, String categoryCode, String categoryName,
            BigDecimal baseWeightG, FoodCitation source) {
        this.detailId = detailId;
        this.mealId = mealId;
        this.displayOrder = displayOrder;
        this.foodNo = foodNo;
        this.foodName = foodName;
        this.cookingState = cookingState;
        this.weightG = weightG;
        this.categoryCode = categoryCode;
        this.categoryName = categoryName;
        this.baseWeightG = baseWeightG;
        this.source = source;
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

    /**
     * 登録時の食品群コードを返す。
     *
     * @return 登録時の食品群コード
     */
    public String getCategoryCode() {
        return categoryCode;
    }

    /**
     * 登録時の食品群名を返す。
     *
     * @return 登録時の食品群名
     */
    public String getCategoryName() {
        return categoryName;
    }

    /**
     * 可食部基準重量を返す。
     *
     * @return 可食部基準重量
     */
    public BigDecimal getBaseWeightG() {
        return baseWeightG;
    }

    /**
     * 登録時の出典を返す。
     *
     * @return 登録時の出典
     */
    public FoodCitation getSource() {
        return source;
    }
}
