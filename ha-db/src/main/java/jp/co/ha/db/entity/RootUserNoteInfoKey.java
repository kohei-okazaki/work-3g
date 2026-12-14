package jp.co.ha.db.entity;

import java.io.Serializable;

/**
 * 管理者メモの主キーを保持する。
 *
 * @version 1.0.0
 */
public class RootUserNoteInfoKey implements Serializable {

    /** メモユーザ情報ID。 */
    private Long seqRootUserNoteInfoId;

    /**
     * メモユーザ情報IDを返す。
     *
     * @return メモユーザ情報ID
     */
    public Long getSeqRootUserNoteInfoId() {
        return seqRootUserNoteInfoId;
    }

    /**
     * メモユーザ情報IDを設定する。
     *
     * @param seqRootUserNoteInfoId
     *     メモユーザ情報ID
     */
    public void setSeqRootUserNoteInfoId(Long seqRootUserNoteInfoId) {
        this.seqRootUserNoteInfoId = seqRootUserNoteInfoId;
    }
}
