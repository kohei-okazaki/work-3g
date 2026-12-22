package jp.co.ha.business.io.file.csv.model;

import java.math.BigDecimal;

import org.apache.commons.csv.CSVFormat;

import jp.co.ha.common.log.annotation.Mask;

/**
 * 日次健康情報データ分析連携CSV Model
 *
 * @version 1.0.0
 */
public class DailyHealthInfoCsvModel {

    /** バッチで明細より先に出力する列名 */
    public static final String HEADER = CSVFormat.RFC4180.format(
            "seqHealthInfoId", "seqUserId", "height", "weight", "bmi", "standardWeight",
            "healthInfoRegDate", "bodyFatPercentage", "muscleMass", "waistCircumference");

    /** 健康情報ID */
    private Long seqHealthInfoId;
    /** ユーザID */
    private Long seqUserId;
    /** 身長 */
    @Mask
    private BigDecimal height;
    /** 体重 */
    @Mask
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
    /** 身長と体重から算出した体格指数（BMI） */
    @Mask
    private BigDecimal bmi;
    /** 標準体重 */
    @Mask
    private BigDecimal standardWeight;
    /** 健康情報作成日時 */
    private String healthInfoRegDate;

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
     * バッチが改行を付加するため、レコード区切りを含めずに列順を固定して整形する。
     *
     * @return CSVの明細1件
     */
    public String toCsvLine() {
        return CSVFormat.RFC4180.format(
                seqHealthInfoId, seqUserId, height, weight, bmi, standardWeight,
                healthInfoRegDate, bodyFatPercentage, muscleMass, waistCircumference);
    }
}
