package jp.co.ha.business.healthinfo.dto;

import java.math.BigDecimal;

import jp.co.ha.common.log.annotation.Mask;

/**
 * 健康情報照会詳細DTO
 *
 * @version 1.0.0
 */
public class HealthInfoRefDetailDto {

    /** 健康情報ID */
    private Long seqHealthInfoId;
    /** ユーザID */
    private Long seqUserId;
    /** 身長 */
    private BigDecimal height;
    /** 体重 */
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
    /** 身長と体重から算出した体格指数（BMI） */
    private BigDecimal bmi;
    /** 標準体重 */
    private BigDecimal standardWeight;
    /** 健康情報作成日時 */
    private String healthInfoRegDate;
    /** BMI範囲マスタID */
    private Long seqBmiRangeMtId;
    /** 肥満度ステータス */
    private String overWeightStatus;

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
     * @return 身長と体重から算出した体格指数（BMI）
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
     * @return 身長を基に算出した標準体重（kg）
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

    /**
     * 健康情報作成日時を返す
     *
     * @return 健康情報作成日時
     */
    public String getHealthInfoRegDate() {
        return healthInfoRegDate;
    }

    /**
     * 健康情報作成日時を設定する
     *
     * @param healthInfoRegDate
     *     健康情報作成日時
     */
    public void setHealthInfoRegDate(String healthInfoRegDate) {
        this.healthInfoRegDate = healthInfoRegDate;
    }

    /**
     * BMI範囲マスタIDを返す
     *
     * @return 測定値が該当するBMI範囲マスタID
     */
    public Long getSeqBmiRangeMtId() {
        return seqBmiRangeMtId;
    }

    /**
     * BMI範囲マスタIDを設定する
     *
     * @param seqBmiRangeMtId
     *     BMI範囲マスタID
     */
    public void setSeqBmiRangeMtId(Long seqBmiRangeMtId) {
        this.seqBmiRangeMtId = seqBmiRangeMtId;
    }

    /**
     * 肥満度ステータスを返す
     *
     * @return BMI範囲マスタの肥満度ステータス
     */
    public String getOverWeightStatus() {
        return overWeightStatus;
    }

    /**
     * 肥満度ステータスを設定する
     *
     * @param overWeightStatus
     *     肥満度ステータス
     */
    public void setOverWeightStatus(String overWeightStatus) {
        this.overWeightStatus = overWeightStatus;
    }

}
