package jp.co.ha.db.entity;

import java.io.Serializable;
import java.time.LocalDateTime;

import jp.co.ha.common.db.annotation.Entity;
import jp.co.ha.common.log.annotation.Ignore;

/**
 * 問い合わせステータスマスタの一行を表す。
 *
 * @version 1.0.0
 */
@Entity
public class InquiryStatusMt implements Serializable {

    /** 問い合わせステータス。 */
    private String inquiryStatus;
    /** 名前。 */
    private String name;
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
     * 名前を返す。
     *
     * @return 名前
     */
    public String getName() {
        return name;
    }

    /**
     * 名前を設定する。
     *
     * @param name
     *     名前
     */
    public void setName(String name) {
        this.name = name;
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
