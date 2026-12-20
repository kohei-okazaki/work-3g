package jp.co.ha.db.entity;

import java.io.Serializable;
import java.time.LocalDateTime;

import jp.co.ha.common.db.annotation.Entity;
import jp.co.ha.common.log.annotation.Ignore;

/**
 * ユーザ回復トークンの一行を表す。
 *
 * @version 1.0.0
 */
@Entity
public class UserRecoveryToken implements Serializable {

    /** アカウント回復トークン情報ID。 */
    private Long seqUserRecoveryTokenId;
    /** ユーザID。 */
    private Long seqUserId;
    /** 旧方式のトークン。 */
    private String token;
    /** トークン作成日時。 */
    private LocalDateTime tokenCreateDate;
    /** 削除フラグ。 */
    private Boolean deleteFlag;
    /** 登録日時。 */
    private LocalDateTime regDate;
    /** 更新日時。 */
    private LocalDateTime updateDate;
    /** 直列化形式の互換性を判定する識別子。 */
    @Ignore
    private static final long serialVersionUID = 1L;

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
     * 旧方式のトークンを返す。
     *
     * @return 旧方式のトークン
     */
    public String getToken() {
        return token;
    }

    /**
     * 旧方式のトークンを設定する。
     *
     * @param token
     *     旧方式のトークン
     */
    public void setToken(String token) {
        this.token = token;
    }

    /**
     * トークン作成日時を返す。
     *
     * @return トークン作成日時
     */
    public LocalDateTime getTokenCreateDate() {
        return tokenCreateDate;
    }

    /**
     * トークン作成日時を設定する。
     *
     * @param tokenCreateDate
     *     トークン作成日時
     */
    public void setTokenCreateDate(LocalDateTime tokenCreateDate) {
        this.tokenCreateDate = tokenCreateDate;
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
