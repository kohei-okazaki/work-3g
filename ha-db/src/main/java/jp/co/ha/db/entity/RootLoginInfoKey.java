package jp.co.ha.db.entity;

import java.io.Serializable;

/**
 * 管理者ログイン情報の主キーを保持する。
 *
 * @version 1.0.0
 */
public class RootLoginInfoKey implements Serializable {

    /** 管理者サイトユーザログイン情報ID。 */
    private Long seqRootLoginInfoId;

    /**
     * 管理者サイトユーザログイン情報IDを返す。
     *
     * @return 管理者サイトユーザログイン情報ID
     */
    public Long getSeqRootLoginInfoId() {
        return seqRootLoginInfoId;
    }

    /**
     * 管理者サイトユーザログイン情報IDを設定する。
     *
     * @param seqRootLoginInfoId
     *     管理者サイトユーザログイン情報ID
     */
    public void setSeqRootLoginInfoId(Long seqRootLoginInfoId) {
        this.seqRootLoginInfoId = seqRootLoginInfoId;
    }
}
