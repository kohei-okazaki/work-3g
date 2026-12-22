package jp.co.ha.business.api.healthinfoapp.request;

import java.math.BigDecimal;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.business.dto.BodyComposition;
import jp.co.ha.common.log.annotation.Mask;
import jp.co.ha.common.type.RegexType;
import jp.co.ha.common.validator.annotation.Pattern;
import jp.co.ha.common.web.form.BaseApiRequest;

/**
 * 健康情報登録リクエストAPIクラス
 *
 * @version 1.0.0
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class HealthInfoRegistApiRequest extends BaseAppApiRequest
        implements BaseApiRequest {

    /** 身長 */
    @Mask
    @NotNull(message = "heightが未設定です")
    @Pattern(regixPattern = RegexType.DECIMAL, message = "heightが数値でありません")
    @JsonProperty("height")
    private BigDecimal height;
    /** 体重 */
    @Mask
    @NotNull(message = "weightが未設定です")
    @Pattern(regixPattern = RegexType.DECIMAL, message = "weightが数値でありません")
    @JsonProperty("weight")
    private BigDecimal weight;

    /** 体脂肪率 */
    @Mask
    @JsonProperty("body_fat_percentage")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal bodyFatPercentage;

    /** 筋肉量 */
    @Mask
    @JsonProperty("muscle_mass")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal muscleMass;

    /** 腹囲 */
    @Mask
    @JsonProperty("waist_circumference")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal waistCircumference;
    /** トランザクションID */
    @JsonProperty("transaction_id")
    private String transactionId;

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

    /**
     * 体重を返す
     *
     * @return 計測した体重（kg）
     */
    public BigDecimal getWeight() {
        return weight;
    }

    /**
     * 体重を設定する
     *
     * @param weight
     *     体重
     */
    public void setWeight(BigDecimal weight) {
        this.weight = weight;
    }

    /**
     * 体脂肪率を返す。
     *
     * @return 体脂肪率、未登録時はnull
     */
    public BigDecimal getBodyFatPercentage() {
        return bodyFatPercentage;
    }

    /**
     * 体脂肪率を設定する。
     *
     * @param bodyFatPercentage
     *     体脂肪率、未登録時はnull
     */
    public void setBodyFatPercentage(BigDecimal bodyFatPercentage) {
        this.bodyFatPercentage = bodyFatPercentage;
    }


    /**
     * 筋肉量を返す。
     *
     * @return 筋肉量、未登録時はnull
     */
    public BigDecimal getMuscleMass() {
        return muscleMass;
    }

    /**
     * 筋肉量を設定する。
     *
     * @param muscleMass
     *     筋肉量、未登録時はnull
     */
    public void setMuscleMass(BigDecimal muscleMass) {
        this.muscleMass = muscleMass;
    }


    /**
     * 腹囲を返す。
     *
     * @return 腹囲、未登録時はnull
     */
    public BigDecimal getWaistCircumference() {
        return waistCircumference;
    }

    /**
     * 腹囲を設定する。
     *
     * @param waistCircumference
     *     腹囲、未登録時はnull
     */
    public void setWaistCircumference(BigDecimal waistCircumference) {
        this.waistCircumference = waistCircumference;
    }

    /**
     * 体組成の入力値を検証する。
     *
     * @return 未登録または登録可能ならtrue
     */
    @JsonIgnore
    @AssertTrue(message = "体脂肪率は0超100未満、筋肉量は体重以下、各項目は1000未満の正数で小数3桁以内にしてください")
    public boolean isCompositionValid() {
        return new BodyComposition(bodyFatPercentage, muscleMass, waistCircumference)
                .validFor(weight);
    }

    /**
     * トランザクションIDを返す
     *
     * @return トランザクションID
     */
    public String getTransactionId() {
        return transactionId;
    }

    /**
     * トランザクションIDを設定する
     *
     * @param transactionId
     *     トランザクションID
     */
    public void setTransactionId(String transactionId) {
        this.transactionId = transactionId;
    }

}
