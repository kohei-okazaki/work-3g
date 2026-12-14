package jp.co.ha.db.entity;

import java.io.Serializable;

/**
 * 管理者権限マスタの主キーを保持する。
 *
 * @version 1.0.0
 */
public class RootRoleMtKey implements Serializable {

    /** 管理者サイト権限マスタID。 */
    private Long seqRootRoleMtId;

    /**
     * 管理者サイト権限マスタIDを返す。
     *
     * @return 管理者サイト権限マスタID
     */
    public Long getSeqRootRoleMtId() {
        return seqRootRoleMtId;
    }

    /**
     * 管理者サイト権限マスタIDを設定する。
     *
     * @param seqRootRoleMtId
     *     管理者サイト権限マスタID
     */
    public void setSeqRootRoleMtId(Long seqRootRoleMtId) {
        this.seqRootRoleMtId = seqRootRoleMtId;
    }
}
