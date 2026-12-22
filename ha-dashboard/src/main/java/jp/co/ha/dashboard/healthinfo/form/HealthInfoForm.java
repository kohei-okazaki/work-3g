package jp.co.ha.dashboard.healthinfo.form;

import java.math.BigDecimal;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jp.co.ha.business.dto.BodyComposition;
import jp.co.ha.common.log.annotation.Mask;
import jp.co.ha.common.validator.annotation.Decimal;
import jp.co.ha.common.web.form.BaseForm;

/**
 * 健康情報入力画面フォームクラス
 *
 * @version 1.0.0
 */
public class HealthInfoForm implements BaseForm {

    /** 健康情報ID */
    private Long seqHealthInfoId;
    /** 身長 */
    @Mask
    @NotNull(message = "身長が未入力です")
    @Decimal(min = "1", max = "300", message = "身長が不正な値です")
    private BigDecimal height;
    /** 体重 */
    @Mask
    @NotNull(message = "体重が未入力です")
    @Decimal(min = "1", max = "300", message = "体重が不正な値です")
    private BigDecimal weight;

    /** 体脂肪率 */
    @Mask
    private BigDecimal bodyFatPercentage;

    /** 筋肉量 */
    @Mask
    private BigDecimal muscleMass;

    /** 腹囲 */
    @Mask
    private BigDecimal waistCircumference;

    /** 体脂肪量 */
    @Mask
    private BigDecimal bodyFatMass;

    /** 除脂肪体重 */
    @Mask
    private BigDecimal leanBodyMass;
    /** 登録結果の画面表示に使う体格指数（BMI） */
    @Mask
    private BigDecimal bmi;
    /** 標準体重 */
    @Mask
    private BigDecimal standardWeight;

    /**
     * 健康情報IDを返す
     *
     * @return 健康情報ID
     */
    public Long getSeqHealthInfoId() {
        return seqHealthInfoId;
    }

    /**
     * 健康情報IDを設定する
     *
     * @param seqHealthInfoId
     *     健康情報ID
     */
    public void setSeqHealthInfoId(Long seqHealthInfoId) {
        this.seqHealthInfoId = seqHealthInfoId;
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
     * 体脂肪量を返す。
     *
     * @return 体脂肪量、未登録時はnull
     */
    public BigDecimal getBodyFatMass() {
        return bodyFatMass;
    }

    /**
     * 体脂肪量を設定する。
     *
     * @param bodyFatMass
     *     体脂肪量、未登録時はnull
     */
    public void setBodyFatMass(BigDecimal bodyFatMass) {
        this.bodyFatMass = bodyFatMass;
    }


    /**
     * 除脂肪体重を返す。
     *
     * @return 除脂肪体重、未登録時はnull
     */
    public BigDecimal getLeanBodyMass() {
        return leanBodyMass;
    }

    /**
     * 除脂肪体重を設定する。
     *
     * @param leanBodyMass
     *     除脂肪体重、未登録時はnull
     */
    public void setLeanBodyMass(BigDecimal leanBodyMass) {
        this.leanBodyMass = leanBodyMass;
    }

    /**
     * BMIを返す
     *
     * @return 登録結果に含まれる体格指数（BMI）
     */
    public BigDecimal getBmi() {
        return bmi;
    }

    /**
     * BMIを設定する
     *
     * @param bmi
     *     身長と体重から算出した体格指数（BMI）
     */
    public void setBmi(BigDecimal bmi) {
        this.bmi = bmi;
    }

    /**
     * 標準体重を返す
     *
     * @return 標準体重
     */
    public BigDecimal getStandardWeight() {
        return standardWeight;
    }

    /**
     * 標準体重を設定する
     *
     * @param standardWeight
     *     標準体重
     */
    public void setStandardWeight(BigDecimal standardWeight) {
        this.standardWeight = standardWeight;
    }

}
