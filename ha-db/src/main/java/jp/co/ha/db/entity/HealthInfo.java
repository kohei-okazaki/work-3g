package jp.co.ha.db.entity;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import jp.co.ha.common.db.annotation.Entity;
import jp.co.ha.common.log.annotation.Mask;
import jp.co.ha.common.log.annotation.Ignore;

/**
 * 健康情報の一行を表す。
 *
 * @version 1.0.0
 */
@Entity
public class HealthInfo implements Serializable {

    /** 健康情報ID。 */
    private Long seqHealthInfoId;
    /** ユーザID。 */
    private Long seqUserId;
    /** 身長。 */
    @Mask
    private BigDecimal height;
    /** 体重。 */
    @Mask
    private BigDecimal weight;
    /** BMI。 */
    @Mask
    private BigDecimal bmi;
    /** 標準体重。 */
    @Mask
    private BigDecimal standardWeight;
    /** 健康情報登録日時。 */
    private LocalDateTime healthInfoRegDate;
    /** BMI範囲マスタID。 */
    private Long seqBmiRangeMtId;
    /** 論理削除フラグ。 */
    private Boolean deleteFlag;
    /** 登録日時。 */
    private LocalDateTime regDate;
    /** 更新日時。 */
    private LocalDateTime updateDate;
    /** 直列化形式の互換性を判定する識別子。 */
    @Ignore
    private static final long serialVersionUID = 1L;

    /**
     * 健康情報IDを返す。
     *
     * @return 健康情報ID
     */
    public Long getSeqHealthInfoId() {
        return seqHealthInfoId;
    }

    /**
     * 健康情報IDを設定する。
     *
     * @param seqHealthInfoId
     *     健康情報ID
     */
    public void setSeqHealthInfoId(Long seqHealthInfoId) {
        this.seqHealthInfoId = seqHealthInfoId;
    }

    /**
     * ユーザIDを返す。
     *
     * @return ユーザID
     */
    public Long getSeqUserId() {
        return seqUserId;
    }

    /**
     * ユーザIDを設定する。
     *
     * @param seqUserId
     *     ユーザID
     */
    public void setSeqUserId(Long seqUserId) {
        this.seqUserId = seqUserId;
    }

    /**
     * 身長を返す。
     *
     * @return 身長
     */
    public BigDecimal getHeight() {
        return height;
    }

    /**
     * 身長を設定する。
     *
     * @param height
     *     身長
     */
    public void setHeight(BigDecimal height) {
        this.height = height;
    }

    /**
     * 体重を返す。
     *
     * @return 体重
     */
    public BigDecimal getWeight() {
        return weight;
    }

    /**
     * 体重を設定する。
     *
     * @param weight
     *     体重
     */
    public void setWeight(BigDecimal weight) {
        this.weight = weight;
    }

    /**
     * BMIを返す。
     *
     * @return BMI
     */
    public BigDecimal getBmi() {
        return bmi;
    }

    /**
     * BMIを設定する。
     *
     * @param bmi
     *     BMI
     */
    public void setBmi(BigDecimal bmi) {
        this.bmi = bmi;
    }

    /**
     * 標準体重を返す。
     *
     * @return 標準体重
     */
    public BigDecimal getStandardWeight() {
        return standardWeight;
    }

    /**
     * 標準体重を設定する。
     *
     * @param standardWeight
     *     標準体重
     */
    public void setStandardWeight(BigDecimal standardWeight) {
        this.standardWeight = standardWeight;
    }

    /**
     * 健康情報登録日時を返す。
     *
     * @return 健康情報登録日時
     */
    public LocalDateTime getHealthInfoRegDate() {
        return healthInfoRegDate;
    }

    /**
     * 健康情報登録日時を設定する。
     *
     * @param healthInfoRegDate
     *     健康情報登録日時
     */
    public void setHealthInfoRegDate(LocalDateTime healthInfoRegDate) {
        this.healthInfoRegDate = healthInfoRegDate;
    }

    /**
     * BMI範囲マスタIDを返す。
     *
     * @return BMI範囲マスタID
     */
    public Long getSeqBmiRangeMtId() {
        return seqBmiRangeMtId;
    }

    /**
     * BMI範囲マスタIDを設定する。
     *
     * @param seqBmiRangeMtId
     *     BMI範囲マスタID
     */
    public void setSeqBmiRangeMtId(Long seqBmiRangeMtId) {
        this.seqBmiRangeMtId = seqBmiRangeMtId;
    }

    /**
     * 論理削除フラグを返す。
     *
     * @return 論理削除フラグ
     */
    public Boolean getDeleteFlag() {
        return deleteFlag;
    }

    /**
     * 論理削除フラグを設定する。
     *
     * @param deleteFlag
     *     論理削除フラグ
     */
    public void setDeleteFlag(Boolean deleteFlag) {
        this.deleteFlag = deleteFlag;
    }

    /**
     * 登録日時を返す。
     *
     * @return 登録日時
     */
    public LocalDateTime getRegDate() {
        return regDate;
    }

    /**
     * 登録日時を設定する。
     *
     * @param regDate
     *     登録日時
     */
    public void setRegDate(LocalDateTime regDate) {
        this.regDate = regDate;
    }

    /**
     * 更新日時を返す。
     *
     * @return 更新日時
     */
    public LocalDateTime getUpdateDate() {
        return updateDate;
    }

    /**
     * 更新日時を設定する。
     *
     * @param updateDate
     *     更新日時
     */
    public void setUpdateDate(LocalDateTime updateDate) {
        this.updateDate = updateDate;
    }

}
