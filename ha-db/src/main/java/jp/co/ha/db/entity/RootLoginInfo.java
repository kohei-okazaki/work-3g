package jp.co.ha.db.entity;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

import jp.co.ha.common.db.annotation.Entity;
import jp.co.ha.common.log.annotation.Ignore;

import jp.co.ha.common.log.annotation.Mask;

/**
 * 管理者ログイン情報の一行を表す。
 *
 * @version 1.0.0
 */
@Entity
public class RootLoginInfo implements Serializable {

    /** 直列化形式の互換性を判定する識別子。 */
    @Ignore
    private static final long serialVersionUID = 1L;
    /** 管理者サイトユーザログイン情報ID。 */
    private Long seqRootLoginInfoId;
    /** パスワード（ハッシュ値）。 */
    @Mask
    private String password;
    /** パスワード有効期限。 */
    private LocalDate passwordExpire;
    /** 管理者サイトユーザ権限管理マスタID。 */
    private Long seqRootUserRoleMngMtId;
    /** 備考。 */
    private String remarks;
    /** 削除フラグ。 */
    private Boolean deleteFlag;
    /** 登録日時。 */
    private LocalDateTime regDate;
    /** 更新日時。 */
    private LocalDateTime updateDate;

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

    /**
     * パスワード（ハッシュ値）を返す。
     *
     * @return パスワード（ハッシュ値）
     */
    public String getPassword() {
        return password;
    }

    /**
     * パスワード（ハッシュ値）を設定する。
     *
     * @param password
     *     パスワード（ハッシュ値）
     */
    public void setPassword(String password) {
        this.password = password;
    }

    /**
     * パスワード有効期限を返す。
     *
     * @return パスワード有効期限
     */
    public LocalDate getPasswordExpire() {
        return passwordExpire;
    }

    /**
     * パスワード有効期限を設定する。
     *
     * @param passwordExpire
     *     パスワード有効期限
     */
    public void setPasswordExpire(LocalDate passwordExpire) {
        this.passwordExpire = passwordExpire;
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
     * 備考を返す。
     *
     * @return 備考
     */
    public String getRemarks() {
        return remarks;
    }

    /**
     * 備考を設定する。
     *
     * @param remarks
     *     備考
     */
    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }

    /**
     * 削除フラグを返す。
     *
     * @return 削除フラグ
     */
    public Boolean getDeleteFlag() {
        return deleteFlag;
    }

    /**
     * 削除フラグを設定する。
     *
     * @param deleteFlag
     *     削除フラグ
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
