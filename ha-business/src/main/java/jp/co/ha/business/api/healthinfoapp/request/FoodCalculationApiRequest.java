package jp.co.ha.business.api.healthinfoapp.request;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.log.annotation.Mask;
import jp.co.ha.common.web.form.BaseApiRequest;

/**
 * 食品の重量換算に使用する要求項目を保持する。
 *
 * @version 1.0.0
 */
public final class FoodCalculationApiRequest extends BaseAppApiRequest implements BaseApiRequest {

    /** 食品番号 */
    @JsonProperty("food_no")
    private String foodNo;
    /** 参照する食品成分表の版ID */
    @JsonProperty("version_id")
    private Long versionId;
    /** 可食部の重量（g） */
    @Mask
    @JsonProperty("weight_g")
    private BigDecimal weightG;

    /**
     * 食品番号を返す。
     *
     * @return 食品番号
     */
    public String getFoodNo() {
        return foodNo;
    }

    /**
     * 食品番号を設定する。
     *
     * @param foodNo
     *     食品番号
     */
    public void setFoodNo(String foodNo) {
        this.foodNo = foodNo;
    }

    /**
     * 参照する食品成分表の版IDを返す。
     *
     * @return 参照する食品成分表の版ID
     */
    public Long getVersionId() {
        return versionId;
    }

    /**
     * 参照する食品成分表の版IDを設定する。
     *
     * @param versionId
     *     参照する食品成分表の版ID
     */
    public void setVersionId(Long versionId) {
        this.versionId = versionId;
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
     * 可食部の重量（g）を設定する。
     *
     * @param weightG
     *     可食部の重量（g）
     */
    public void setWeightG(BigDecimal weightG) {
        this.weightG = weightG;
    }
}
