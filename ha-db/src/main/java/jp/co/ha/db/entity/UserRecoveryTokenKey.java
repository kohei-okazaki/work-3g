package jp.co.ha.db.entity;

import java.io.Serializable;

/**
 * ユーザ回復トークンの主キーを保持する。
 *
 * @version 1.0.0
 */
public class UserRecoveryTokenKey implements Serializable {

    /** アカウント回復トークン情報ID。 */
    private Long seqUserRecoveryTokenId;

    /**
     * アカウント回復トークン情報IDを返す。
     *
     * @return アカウント回復トークン情報ID
     */
    public Long getSeqUserRecoveryTokenId() {
        return seqUserRecoveryTokenId;
    }

    /**
     * アカウント回復トークン情報IDを設定する。
     *
     * @param seqUserRecoveryTokenId
     *     アカウント回復トークン情報ID
     */
    public void setSeqUserRecoveryTokenId(Long seqUserRecoveryTokenId) {
        this.seqUserRecoveryTokenId = seqUserRecoveryTokenId;
    }
}
