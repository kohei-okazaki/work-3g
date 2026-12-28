package jp.co.ha.root.contents.healthinfo.request;

import java.math.BigDecimal;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.business.dto.BodyComposition;
import jp.co.ha.common.log.annotation.Mask;
import jp.co.ha.common.validator.annotation.Decimal;
import jp.co.ha.common.web.form.BaseApiRequest;
import jp.co.ha.root.base.BaseRootApiRequest;

/**
 * 健康情報編集APIリクエスト
 *
 * @version 1.0.0
 */
public class HealthInfoEditApiRequest extends BaseRootApiRequest
        implements BaseApiRequest {

    /** ユーザID */
    @JsonProperty("seq_user_id")
    @NotNull(message = "seq_user_id is required")
    private Long seqUserId;

    /** 健康指標の再計算に使う正の身長（cm）。 */
    @JsonProperty("height")
    @Decimal(min = "0", minEqual = false, message = "height is positive")
    @NotNull(message = "height is required")
    private BigDecimal height;

    /** 健康指標の再計算に使う正の体重（kg）。 */
    @JsonProperty("weight")
    @Decimal(min = "0", minEqual = false, message = "weight is positive")
    @NotNull(message = "weight is required")
    private BigDecimal weight;

    /** 体脂肪率 */
    @Mask
    @JsonProperty("body_fat_percentage")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal bodyFatPercentage;
    /** 体脂肪率の明示指定（nullを含む） */
    private boolean bodyFatPercentageSpecified;

    /** 筋肉量 */
    @Mask
    @JsonProperty("muscle_mass")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal muscleMass;
    /** 筋肉量の明示指定（nullを含む） */
    private boolean muscleMassSpecified;

    /** 腹囲 */
    @Mask
    @JsonProperty("waist_circumference")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal waistCircumference;
    /** 腹囲の明示指定（nullを含む） */
    private boolean waistCircumferenceSpecified;

    /**
     * ユーザIDを返す
     *
     * @return ユーザID
     */
    public Long getSeqUserId() {
        return seqUserId;
    }

    /**
     * ユーザIDを設定する
     *
     * @param seqUserId
     *     ユーザID
     */
    public void setSeqUserId(Long seqUserId) {
        this.seqUserId = seqUserId;
    }

    /**
     * 身長を返す
     *
     * @return 身長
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
     * @return 体重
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
        this.bodyFatPercentageSpecified = true;
    }

    /**
     * 体脂肪率の更新指定を調べる。
     *
     * @return 明示指定ならtrue
     */
    public boolean hasBodyFatPercentage() {
        return bodyFatPercentageSpecified;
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
        this.muscleMassSpecified = true;
    }

    /**
     * 筋肉量の更新指定を調べる。
     *
     * @return 明示指定ならtrue
     */
    public boolean hasMuscleMass() {
        return muscleMassSpecified;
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
        this.waistCircumferenceSpecified = true;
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
     * 腹囲の更新指定を調べる。
     *
     * @return 明示指定ならtrue
     */
    public boolean hasWaistCircumference() {
        return waistCircumferenceSpecified;
    }

}
