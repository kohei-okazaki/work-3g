package jp.co.ha.db.entity;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import jp.co.ha.common.db.annotation.Entity;
import jp.co.ha.common.log.annotation.Ignore;

/**
 * ユーザ健康目標の一行を表す。
 *
 * @version 1.0.0
 */
@Entity
public class UserHealthGoal implements Serializable {

    /** 目標ID。 */
    private Long seqHealthGoalId;
    /** ユーザID。 */
    private Long seqUserId;
    /** 体重。 */
    private BigDecimal weight;
    /** 目標設定時点に記録済みだった最新の体重。 */
    private BigDecimal baselineWeight;
    /** 削除フラグ。 */
    private Boolean deleteFlag;
    /** 登録日時。 */
    private LocalDateTime regDate;
    /** 更新日時。 */
    private LocalDateTime updateDate;
    /** 直列化形式の互換性を判定する識別子。 */
    @Ignore
    private static final long serialVersionUID = 1L;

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
