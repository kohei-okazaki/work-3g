package jp.co.ha.db.entity;

import java.io.Serializable;

/**
 * ユーザ健康目標の主キーを保持する。
 *
 * @version 1.0.0
 */
public class UserHealthGoalKey implements Serializable {

    /** 目標ID。 */
    private Long seqHealthGoalId;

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
}
