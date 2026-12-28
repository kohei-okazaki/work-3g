package jp.co.ha.db.entity;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import jp.co.ha.common.db.annotation.Entity;
import jp.co.ha.common.log.annotation.Ignore;
import jp.co.ha.common.log.annotation.Mask;

/**
 * ユーザ健康目標の一行を表す。
 *
 * @version 1.0.0
 */
@Entity
public class UserHealthGoal implements Serializable {

    /** 直列化形式の互換性を判定する識別子。 */
    @Ignore
    private static final long serialVersionUID = 1L;
    /** 目標ID。 */
    private Long seqHealthGoalId;
    /** ユーザID。 */
    private Long seqUserId;
    /** 体重。 */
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

    /** 基準体脂肪率 */
    @Mask
    private BigDecimal baselineBodyFatPercentage;

    /** 基準筋肉量 */
    @Mask
    private BigDecimal baselineMuscleMass;

    /** 基準腹囲 */
    @Mask
    private BigDecimal baselineWaistCircumference;
    /** 目標設定時点に記録済みだった最新の体重。 */
    private BigDecimal baselineWeight;
    /** 削除フラグ。 */
    private Boolean deleteFlag;
    /** 登録日時。 */
    private LocalDateTime regDate;
    /** 更新日時。 */
    private LocalDateTime updateDate;

    /**
     * 目標IDを返す。
     *
     * @return 目標ID
     */
    public Long getSeqHealthGoalId() {
        return seqHealthGoalId;
    }

    /**
     * 目標IDを設定する。
     *
     * @param seqHealthGoalId
     *     目標ID
     */
    public void setSeqHealthGoalId(Long seqHealthGoalId) {
        this.seqHealthGoalId = seqHealthGoalId;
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
     * 基準体脂肪率を返す。
     *
     * @return 基準体脂肪率、未登録時はnull
     */
    public BigDecimal getBaselineBodyFatPercentage() {
        return baselineBodyFatPercentage;
    }

    /**
     * 基準体脂肪率を設定する。
     *
     * @param baselineBodyFatPercentage
     *     基準体脂肪率、未登録時はnull
     */
    public void setBaselineBodyFatPercentage(BigDecimal baselineBodyFatPercentage) {
        this.baselineBodyFatPercentage = baselineBodyFatPercentage;
    }


    /**
     * 基準筋肉量を返す。
     *
     * @return 基準筋肉量、未登録時はnull
     */
    public BigDecimal getBaselineMuscleMass() {
        return baselineMuscleMass;
    }

    /**
     * 基準筋肉量を設定する。
     *
     * @param baselineMuscleMass
     *     基準筋肉量、未登録時はnull
     */
    public void setBaselineMuscleMass(BigDecimal baselineMuscleMass) {
        this.baselineMuscleMass = baselineMuscleMass;
    }


    /**
     * 基準腹囲を返す。
     *
     * @return 基準腹囲、未登録時はnull
     */
    public BigDecimal getBaselineWaistCircumference() {
        return baselineWaistCircumference;
    }

    /**
     * 基準腹囲を設定する。
     *
     * @param baselineWaistCircumference
     *     基準腹囲、未登録時はnull
     */
    public void setBaselineWaistCircumference(BigDecimal baselineWaistCircumference) {
        this.baselineWaistCircumference = baselineWaistCircumference;
    }

    /**
     * 目標設定時の体重を返す。
     *
     * @return 基準体重。測定前または移行前はnull
     */
    public BigDecimal getBaselineWeight() {
        return baselineWeight;
    }

    /**
     * 取得した基準体重を保持する。
     *
     * @param baselineWeight
     *     目標設定時の体重
     */
    public void setBaselineWeight(BigDecimal baselineWeight) {
        this.baselineWeight = baselineWeight;
    }

    /**
     * 削除フラグを返す。
     *
     * @return 削除フラグ
     */
    public Boolean getDeleteFlag() {
        return deleteFlag;
    }

    /**
     * 削除フラグを設定する。
     *
     * @param deleteFlag
     *     削除フラグ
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
