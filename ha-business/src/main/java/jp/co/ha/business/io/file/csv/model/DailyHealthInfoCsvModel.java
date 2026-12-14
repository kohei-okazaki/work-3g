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
            "healthInfoRegDate");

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
    /** 身長と体重から算出した体格指数（BMI） */
    @Mask
    private BigDecimal bmi;
    /** 標準体重 */
    @Mask
    private BigDecimal standardWeight;
    /** 健康情報登録日時 */
    private String healthInfoRegDate;

    /**
     * 健康情報IDを返す
     *
     * @return 対象の健康情報レコードを特定するID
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
     * @return 対象のユーザを特定するID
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
     * 健康情報登録日時を返す
     *
     * @return 健康情報を登録した日時
     */
    public String getHealthInfoRegDate() {
        return healthInfoRegDate;
    }

    /**
     * 健康情報登録日時を設定する
     *
     * @param healthInfoRegDate
     *     健康情報登録日時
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
                healthInfoRegDate);
    }
}
