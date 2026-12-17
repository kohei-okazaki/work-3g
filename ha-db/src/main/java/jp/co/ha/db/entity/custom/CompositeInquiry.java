package jp.co.ha.db.entity.custom;

import java.io.Serializable;
import java.time.LocalDateTime;

import jp.co.ha.common.db.annotation.Entity;
import jp.co.ha.common.log.annotation.Ignore;

/**
 * 以下のテーブルの複合Entity
 * <ul>
 * <li>問い合わせ管理情報</li>
 * <li>問い合わせステータスマスタ</li>
 * <li>問い合わせ種別マスタ</li>
 * </ul>
 *
 * @version 1.0.0
 */
@Entity
public class CompositeInquiry implements Serializable {

    /** 問い合わせID。 */
    private Long seqInquiryMngId;
    /** Javaの直列化形式の互換性を判定するためのバージョン識別子。 */
    @Ignore
    private static final long serialVersionUID = 6656616182654307665L;
    /** ユーザID */
    private Long seqUserId;
    /** 対応者ログインID */
    private Long responderLoginId;
    /** 問い合わせステータス */
    private String inquiryStatus;
    /** 問い合わせステータス名 */
    private String inquiryStatusName;
    /** 問い合わせ種別 */
    private String inquiryType;
    /** 問い合わせ種別名 */
    private String inquiryTypeName;
    /** タイトル */
    private String title;
    /** S3キー */
    private String s3Key;
    /** 登録日時 */
    private LocalDateTime regDate;
    /** 更新日時 */
    private LocalDateTime updateDate;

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
     * ユーザIDを返す
     *
     * @return 問い合わせを登録したユーザの識別子
     */
    public Long getSeqUserId() {
        return seqUserId;
    }

    /**
     * ユーザIDを設定する
     *
     * @param seqUserId
     *     ユーザID
     */
    public void setSeqUserId(Long seqUserId) {
        this.seqUserId = seqUserId;
    }

    /**
     * 対応者ログインIDを返す
     *
     * @return 問い合わせ対応者の管理者サイトログイン情報の識別子
     */
    public Long getResponderLoginId() {
        return responderLoginId;
    }

    /**
     * 対応者ログインIDを設定する
     *
     * @param responderLoginId
     *     対応者ログインID
     */
    public void setResponderLoginId(Long responderLoginId) {
        this.responderLoginId = responderLoginId;
    }

    /**
     * 問い合わせステータスを返す
     *
     * @return 問い合わせの現在の対応状況を識別するコード
     */
    public String getInquiryStatus() {
        return inquiryStatus;
    }

    /**
     * 問い合わせステータスを設定する
     *
     * @param inquiryStatus
     *     問い合わせステータス
     */
    public void setInquiryStatus(String inquiryStatus) {
        this.inquiryStatus = inquiryStatus;
    }

    /**
     * 問い合わせステータス名を返す
     *
     * @return 問い合わせの対応状況の表示名
     */
    public String getInquiryStatusName() {
        return inquiryStatusName;
    }

    /**
     * 問い合わせステータス名を設定する
     *
     * @param inquiryStatusName
     *     問い合わせステータス名
     */
    public void setInquiryStatusName(String inquiryStatusName) {
        this.inquiryStatusName = inquiryStatusName;
    }

    /**
     * 問い合わせ種別を返す
     *
     * @return 問い合わせの種別を識別するコード
     */
    public String getInquiryType() {
        return inquiryType;
    }

    /**
     * 問い合わせ種別を設定する
     *
     * @param inquiryType
     *     問い合わせ種別
     */
    public void setInquiryType(String inquiryType) {
        this.inquiryType = inquiryType;
    }

    /**
     * 問い合わせ種別名を返す
     *
     * @return 問い合わせ種別の表示名
     */
    public String getInquiryTypeName() {
        return inquiryTypeName;
    }

    /**
     * 問い合わせ種別名を設定する
     *
     * @param inquiryTypeName
     *     問い合わせ種別名
     */
    public void setInquiryTypeName(String inquiryTypeName) {
        this.inquiryTypeName = inquiryTypeName;
    }

    /**
     * タイトルを返す
     *
     * @return 登録された問い合わせの件名
     */
    public String getTitle() {
        return title;
    }

    /**
     * タイトルを設定する
     *
     * @param title
     *     タイトル
     */
    public void setTitle(String title) {
        this.title = title;
    }

    /**
     * S3キーを返す
     *
     * @return 問い合わせ本文の保存先となるS3オブジェクトキー
     */
    public String getS3Key() {
        return s3Key;
    }

    /**
     * S3キーを設定する
     *
     * @param s3Key
     *     S3キー
     */
    public void setS3Key(String s3Key) {
        this.s3Key = s3Key;
    }

    /**
     * 登録日時を返す
     *
     * @return 問い合わせが登録された日時
     */
    public LocalDateTime getRegDate() {
        return regDate;
    }

    /**
     * 登録日時を設定する
     *
     * @param regDate
     *     登録日時
     */
    public void setRegDate(LocalDateTime regDate) {
        this.regDate = regDate;
    }

    /**
     * 更新日時を返す
     *
     * @return 問い合わせが最後に更新された日時
     */
    public LocalDateTime getUpdateDate() {
        return updateDate;
    }

    /**
     * 更新日時を設定する
     *
     * @param updateDate
     *     更新日時
     */
    public void setUpdateDate(LocalDateTime updateDate) {
        this.updateDate = updateDate;
    }

}
