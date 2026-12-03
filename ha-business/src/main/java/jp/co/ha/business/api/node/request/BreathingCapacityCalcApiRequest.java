package jp.co.ha.business.api.node.request;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.business.healthInfo.type.GenderType;
import jp.co.ha.common.web.form.BaseApiRequest;

/**
 * 肺活量計算APIリクエストクラス
 *
 * @version 1.0.0
 */
public class BreathingCapacityCalcApiRequest extends BaseNodeApiRequest
        implements BaseApiRequest {

    /** 年齢 */
    @JsonProperty("age")
    private Integer age;
    /** 性別 */
    @JsonProperty("gender")
    private GenderType genderType;
    /** 身長 */
    @JsonProperty("height")
    private BigDecimal height;

    /**
     * 年齢を返す
     *
     * @return 計算対象者の年齢
     */
    public Integer getAge() {
        return age;
    }

    /**
     * 年齢を設定する
     *
     * @param age
     *     年齢
     */
    public void setAge(Integer age) {
        this.age = age;
    }

    /**
     * 性別を返す
     *
     * @return ユーザの性別を表す区分
     */
    public GenderType getGenderType() {
        return genderType;
    }

    /**
     * 性別を設定する
     *
     * @param genderType
     *     性別
     */
    public void setGenderType(GenderType genderType) {
        this.genderType = genderType;
    }

    /**
     * 身長を返す
     *
     * @return 計測した身長（cm）
     */
    public BigDecimal getHeight() {
        return height;
    }

    /**
     * 身長を設定する
     *
     * @param height
     *     身長
     */
    public void setHeight(BigDecimal height) {
        this.height = height;
    }

}
