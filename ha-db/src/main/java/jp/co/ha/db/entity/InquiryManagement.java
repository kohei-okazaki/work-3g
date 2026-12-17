package jp.co.ha.db.entity;

import java.io.Serializable;
import java.time.LocalDateTime;

import jp.co.ha.common.db.annotation.Entity;
import jp.co.ha.common.log.annotation.Ignore;

/**
 * 問い合わせの一行を表す。
 *
 * @version 1.0.0
 */
@Entity
public class InquiryManagement implements Serializable {

    /** 問い合わせID。 */
    private Long seqInquiryMngId;
    /** ユーザID。 */
    private Long seqUserId;
    /** S3キー。 */
    private String s3Key;
    /** 問い合わせステータス。 */
    private String inquiryStatus;
    /** 問い合わせ種別。 */
    private String inquiryType;
    /** 件名。 */
    private String title;
    /** 論理削除フラグ。 */
    private Boolean deleteFlag;
    /** 登録日時。 */
    private LocalDateTime regDate;
    /** 更新日時。 */
    private LocalDateTime updateDate;
    /** 対応者ログイン情報ID。 */
    private Long responderLoginId;
    /** 直列化形式の互換性を判定する識別子。 */
    @Ignore
    private static final long serialVersionUID = 1L;

    /**
     * 問い合わせIDを返す。
     *
     * @return 問い合わせID
     */
    public Long getSeqInquiryMngId() {
        return seqInquiryMngId;
    }

    /**
     * 問い合わせIDを設定する。
     *
     * @param seqInquiryMngId
     *     問い合わせID
     */
    public void setSeqInquiryMngId(Long seqInquiryMngId) {
        this.seqInquiryMngId = seqInquiryMngId;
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
     * S3キーを返す。
     *
     * @return S3キー
     */
    public String getS3Key() {
        return s3Key;
    }

    /**
     * S3キーを設定する。
     *
     * @param s3Key
     *     S3キー
     */
    public void setS3Key(String s3Key) {
        this.s3Key = s3Key;
    }

    /**
     * 問い合わせステータスを返す。
     *
     * @return 問い合わせステータス
     */
    public String getInquiryStatus() {
        return inquiryStatus;
    }

    /**
     * 問い合わせステータスを設定する。
     *
     * @param inquiryStatus
     *     問い合わせステータス
     */
    public void setInquiryStatus(String inquiryStatus) {
        this.inquiryStatus = inquiryStatus;
    }

    /**
     * 問い合わせ種別を返す。
     *
     * @return 問い合わせ種別
     */
    public String getInquiryType() {
        return inquiryType;
    }

    /**
     * 問い合わせ種別を設定する。
     *
     * @param inquiryType
     *     問い合わせ種別
     */
    public void setInquiryType(String inquiryType) {
        this.inquiryType = inquiryType;
    }

    /**
     * 件名を返す。
     *
     * @return 件名
     */
    public String getTitle() {
        return title;
    }

    /**
     * 件名を設定する。
     *
     * @param title
     *     件名
     */
    public void setTitle(String title) {
        this.title = title;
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

    /**
     * 対応者ログイン情報IDを返す。
     *
     * @return 対応者ログイン情報ID
     */
    public Long getResponderLoginId() {
        return responderLoginId;
    }

    /**
     * 対応者ログイン情報IDを設定する。
     *
     * @param responderLoginId
     *     対応者ログイン情報ID
     */
    public void setResponderLoginId(Long responderLoginId) {
        this.responderLoginId = responderLoginId;
    }

}
