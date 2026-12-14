package jp.co.ha.db.entity;

import java.io.Serializable;

/**
 * BMI範囲マスタの主キーを保持する。
 *
 * @version 1.0.0
 */
public class BmiRangeMtKey implements Serializable {

    /** BMI範囲マスタID。 */
    private Long seqBmiRangeMtId;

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
}
