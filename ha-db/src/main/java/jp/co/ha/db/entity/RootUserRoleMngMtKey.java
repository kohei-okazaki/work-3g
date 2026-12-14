package jp.co.ha.db.entity;

import java.io.Serializable;

/**
 * 管理者権限管理マスタの主キーを保持する。
 *
 * @version 1.0.0
 */
public class RootUserRoleMngMtKey implements Serializable {

    /** 管理者サイトユーザ権限管理マスタID。 */
    private Long seqRootUserRoleMngMtId;

    /**
     * 管理者サイトユーザ権限管理マスタIDを返す。
     *
     * @return 管理者サイトユーザ権限管理マスタID
     */
    public Long getSeqRootUserRoleMngMtId() {
        return seqRootUserRoleMngMtId;
    }

    /**
     * 管理者サイトユーザ権限管理マスタIDを設定する。
     *
     * @param seqRootUserRoleMngMtId
     *     管理者サイトユーザ権限管理マスタID
     */
    public void setSeqRootUserRoleMngMtId(Long seqRootUserRoleMngMtId) {
        this.seqRootUserRoleMngMtId = seqRootUserRoleMngMtId;
    }
}
