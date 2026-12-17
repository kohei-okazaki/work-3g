package jp.co.ha.db.entity;

import java.io.Serializable;
import java.time.LocalDateTime;

import jp.co.ha.common.db.annotation.Entity;
import jp.co.ha.common.log.annotation.Ignore;

/**
 * 管理者権限詳細マスタの一行を表す。
 *
 * @version 1.0.0
 */
@Entity
public class RootUserRoleDetailMt implements Serializable {

    /** 管理者サイトユーザ権限詳細マスタID。 */
    private Long seqRootUserRoleDetailMtId;
    /** 管理者サイトユーザ権限管理マスタID。 */
    private Long seqRootUserRoleMngMtId;
    /** 管理者サイト権限マスタID。 */
    private Long seqRootRoleMtId;
    /** 登録日時。 */
    private LocalDateTime regDate;
    /** 更新日時。 */
    private LocalDateTime updateDate;
    /** 直列化形式の互換性を判定する識別子。 */
    @Ignore
    private static final long serialVersionUID = 1L;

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
