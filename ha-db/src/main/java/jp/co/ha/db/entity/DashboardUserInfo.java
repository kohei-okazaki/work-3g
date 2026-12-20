package jp.co.ha.db.entity;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

import jp.co.ha.common.db.annotation.Crypt;
import jp.co.ha.common.db.annotation.Entity;
import jp.co.ha.common.log.annotation.Mask;
import jp.co.ha.common.log.annotation.Ignore;

/**
 * DASHBOARD_USER_INFO の一行として一般利用者の情報を保持する。
 *
 * @version 1.0.0
 */
@Entity
public class DashboardUserInfo implements Serializable {

    /** ユーザID。 */
    private Long seqUserId;
    /** パスワード（ハッシュ値）。 */
    @Mask
    private String password;
    /** メールアドレス（検索用に暗号化済み）。 */
    @Mask
    @Crypt
    private String mailAddress;
    /** 削除フラグ。 */
    private Boolean deleteFlag;
    /** パスワード有効期限。 */
    private LocalDate passwordExpire;
    /** 備考。 */
    private String remarks;
    /** APIキー。 */
    private String apiKey;
    /** 登録日時。 */
    private LocalDateTime regDate;
    /** 更新日時。 */
    private LocalDateTime updateDate;
    /** 性別。 */
    private Integer genderType;
    /** 誕生日。 */
    private LocalDate birthDate;
    /** 直列化形式の互換性を判定する識別子。 */
    @Ignore
    private static final long serialVersionUID = 1L;

    /**
     * ユーザIDを返す。
     *
     * @return ユーザID
     */
    public Long getSeqUserId() {
        return seqUserId;
    }

    /**
     * ユーザIDを設定する。
     *
     * @param seqUserId
     *     ユーザID
     */
    public void setSeqUserId(Long seqUserId) {
        this.seqUserId = seqUserId;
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
     * メールアドレス（検索用に暗号化済み）を返す。
     *
     * @return メールアドレス（検索用に暗号化済み）
     */
    public String getMailAddress() {
        return mailAddress;
    }

    /**
     * メールアドレス（検索用に暗号化済み）を設定する。
     *
     * @param mailAddress
     *     メールアドレス（検索用に暗号化済み）
     */
    public void setMailAddress(String mailAddress) {
        this.mailAddress = mailAddress;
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
     * APIキーを返す。
     *
     * @return APIキー
     */
    public String getApiKey() {
        return apiKey;
    }

    /**
     * APIキーを設定する。
     *
     * @param apiKey
     *     APIキー
     */
    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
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

    /**
     * 性別を返す。
     *
     * @return 性別
     */
    public Integer getGenderType() {
        return genderType;
    }

    /**
     * 性別を設定する。
     *
     * @param genderType
     *     性別
     */
    public void setGenderType(Integer genderType) {
        this.genderType = genderType;
    }

    /**
     * 誕生日を返す。
     *
     * @return 誕生日
     */
    public LocalDate getBirthDate() {
        return birthDate;
    }

    /**
     * 誕生日を設定する。
     *
     * @param birthDate
     *     誕生日
     */
    public void setBirthDate(LocalDate birthDate) {
        this.birthDate = birthDate;
    }

}
