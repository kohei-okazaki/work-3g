package jp.co.ha.db.entity;

import java.io.Serializable;

/**
 * 管理者権限詳細マスタの主キーを保持する。
 *
 * @version 1.0.0
 */
public class RootUserRoleDetailMtKey implements Serializable {

    /** 管理者サイトユーザ権限詳細マスタID。 */
    private Long seqRootUserRoleDetailMtId;

    /**
     * 管理者サイトユーザ権限詳細マスタIDを返す。
     *
     * @return 管理者サイトユーザ権限詳細マスタID
     */
    public Long getSeqRootUserRoleDetailMtId() {
        return seqRootUserRoleDetailMtId;
    }

    /**
     * 管理者サイトユーザ権限詳細マスタIDを設定する。
     *
     * @param seqRootUserRoleDetailMtId
     *     管理者サイトユーザ権限詳細マスタID
     */
    public void setSeqRootUserRoleDetailMtId(Long seqRootUserRoleDetailMtId) {
        this.seqRootUserRoleDetailMtId = seqRootUserRoleDetailMtId;
    }
}
