package jp.co.ha.db.entity;

import java.io.Serializable;
import java.time.LocalDateTime;

import jp.co.ha.common.db.annotation.Entity;
import jp.co.ha.common.log.annotation.Ignore;

/**
 * 管理者メモの一行を表す。
 *
 * @version 1.0.0
 */
@Entity
public class RootUserNoteInfo implements Serializable {

    /** メモユーザ情報ID。 */
    private Long seqRootUserNoteInfoId;
    /** 管理者サイトユーザログイン情報ID。 */
    private Long seqRootLoginInfoId;
    /** 件名。 */
    private String title;
    /** S3キー。 */
    private String s3Key;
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
     * メモユーザ情報IDを返す。
     *
     * @return メモユーザ情報ID
     */
    public Long getSeqRootUserNoteInfoId() {
        return seqRootUserNoteInfoId;
    }

    /**
     * メモユーザ情報IDを設定する。
     *
     * @param seqRootUserNoteInfoId
     *     メモユーザ情報ID
     */
    public void setSeqRootUserNoteInfoId(Long seqRootUserNoteInfoId) {
        this.seqRootUserNoteInfoId = seqRootUserNoteInfoId;
    }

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
