package jp.co.ha.db.entity;

import java.io.Serializable;
import java.time.LocalDateTime;

import jp.co.ha.common.db.annotation.Entity;
import jp.co.ha.common.log.annotation.Ignore;

/**
 * 管理者権限マスタの一行を表す。
 *
 * @version 1.0.0
 */
@Entity
public class RootRoleMt implements Serializable {

    /** 管理者サイト権限マスタID。 */
    private Long seqRootRoleMtId;
    /** ユーザ権限。 */
    private String role;
    /** ユーザ権限名。 */
    private String roleName;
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
     * ユーザ権限を返す。
     *
     * @return ユーザ権限
     */
    public String getRole() {
        return role;
    }

    /**
     * ユーザ権限を設定する。
     *
     * @param role
     *     ユーザ権限
     */
    public void setRole(String role) {
        this.role = role;
    }

    /**
     * ユーザ権限名を返す。
     *
     * @return ユーザ権限名
     */
    public String getRoleName() {
        return roleName;
    }

    /**
     * ユーザ権限名を設定する。
     *
     * @param roleName
     *     ユーザ権限名
     */
    public void setRoleName(String roleName) {
        this.roleName = roleName;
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
