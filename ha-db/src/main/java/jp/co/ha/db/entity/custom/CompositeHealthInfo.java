package jp.co.ha.db.entity.custom;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jp.co.ha.common.db.annotation.Entity;
import jp.co.ha.common.log.annotation.Ignore;
import jp.co.ha.common.log.annotation.Mask;

/**
 * 健康情報とBMI範囲マスタの複合Entity
 *
 * @version 1.0.0
 */
@Entity
public class CompositeHealthInfo extends CompositeHealthInfoKey {

    /** Javaの直列化形式の互換性を判定するためのバージョン識別子。 */
    @Ignore
    private static final long serialVersionUID = -7954105828273613973L;

    /** 身長 */
    @Mask
    private BigDecimal height;
    /** 体重 */
    @Mask
    private BigDecimal weight;
    /** 身長と体重から算出した体格指数（BMI）。 */
    @Mask
    private BigDecimal bmi;
    /** 標準体重 */
    @Mask
    private BigDecimal standardWeight;
    /** 健康情報登録日時 */
    private LocalDateTime healthInfoRegDate;
    /** BMI範囲マスタID */
    private Long seqBmiRangeMtId;
    /** 範囲下限 */
    private Integer rangeMin;
    /** 範囲上限 */
    private Integer rangeMax;
    /** 肥満度ステータス */
    private String overWeightStatus;

    /**
     * 身長を返す
     *
     * @return 健康情報に登録された身長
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
     * @return 健康情報に登録された体重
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
     *     健康情報に設定する体格指数（BMI）
     */
    public void setBmi(BigDecimal bmi) {
        this.bmi = bmi;
    }

    /**
     * 標準体重を返す
     *
     * @return 登録された身長に対する標準体重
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
     * 健康情報登録日時を返す
     *
     * @return 健康情報が登録された日時
     */
    public LocalDateTime getHealthInfoRegDate() {
        return healthInfoRegDate;
    }

    /**
     * 健康情報登録日時を設定する
     *
     * @param healthInfoRegDate
     *     健康情報登録日時
     */
    public void setHealthInfoRegDate(LocalDateTime healthInfoRegDate) {
        this.healthInfoRegDate = healthInfoRegDate;
    }

    /**
     * BMI範囲マスタIDを返す
     *
     * @return 該当するBMI範囲マスタの識別子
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
     * 範囲下限を返す
     *
     * @return 判定に使うBMI区分の下限値
     */
    public Integer getRangeMin() {
        return rangeMin;
    }

    /**
     * 範囲下限を設定する
     *
     * @param rangeMin
     *     範囲下限
     */
    public void setRangeMin(Integer rangeMin) {
        this.rangeMin = rangeMin;
    }

    /**
     * 範囲上限を返す
     *
     * @return 判定に使うBMI区分の上限値
     */
    public Integer getRangeMax() {
        return rangeMax;
    }

    /**
     * 範囲上限を設定する
     *
     * @param rangeMax
     *     範囲上限
     */
    public void setRangeMax(Integer rangeMax) {
        this.rangeMax = rangeMax;
    }

    /**
     * 肥満度ステータスを返す
     *
     * @return BMI範囲マスタに定義された肥満度の区分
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
