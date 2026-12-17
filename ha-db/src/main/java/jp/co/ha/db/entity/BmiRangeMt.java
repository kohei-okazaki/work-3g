package jp.co.ha.db.entity;

import java.io.Serializable;
import java.time.LocalDateTime;

import jp.co.ha.common.db.annotation.Entity;
import jp.co.ha.common.log.annotation.Ignore;

/**
 * BMI範囲マスタの一行を表す。
 *
 * @version 1.0.0
 */
@Entity
public class BmiRangeMt implements Serializable {

    /** BMI範囲マスタID。 */
    private Long seqBmiRangeMtId;
    /** 範囲下限。 */
    private Integer rangeMin;
    /** 範囲上限。 */
    private Integer rangeMax;
    /** 肥満度ステータス。 */
    private String overWeightStatus;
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
     * 範囲下限を返す。
     *
     * @return 範囲下限
     */
    public Integer getRangeMin() {
        return rangeMin;
    }

    /**
     * 範囲下限を設定する。
     *
     * @param rangeMin
     *     範囲下限
     */
    public void setRangeMin(Integer rangeMin) {
        this.rangeMin = rangeMin;
    }

    /**
     * 範囲上限を返す。
     *
     * @return 範囲上限
     */
    public Integer getRangeMax() {
        return rangeMax;
    }

    /**
     * 範囲上限を設定する。
     *
     * @param rangeMax
     *     範囲上限
     */
    public void setRangeMax(Integer rangeMax) {
        this.rangeMax = rangeMax;
    }

    /**
     * 肥満度ステータスを返す。
     *
     * @return 肥満度ステータス
     */
    public String getOverWeightStatus() {
        return overWeightStatus;
    }

    /**
     * 肥満度ステータスを設定する。
     *
     * @param overWeightStatus
     *     肥満度ステータス
     */
    public void setOverWeightStatus(String overWeightStatus) {
        this.overWeightStatus = overWeightStatus;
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
