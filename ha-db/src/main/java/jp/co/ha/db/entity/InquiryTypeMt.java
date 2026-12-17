package jp.co.ha.db.entity;

import java.io.Serializable;
import java.time.LocalDateTime;

import jp.co.ha.common.db.annotation.Entity;
import jp.co.ha.common.log.annotation.Ignore;

/**
 * 問い合わせ種別マスタの一行を表す。
 *
 * @version 1.0.0
 */
@Entity
public class InquiryTypeMt implements Serializable {

    /** 問い合わせ種別。 */
    private String inquiryType;
    /** 名前。 */
    private String name;
    /** 補足説明。 */
    private String description;
    /** 表示フラグ。 */
    private Boolean dispFlag;
    /** 表示順。 */
    private Integer dispOrder;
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
     * 補足説明を返す。
     *
     * @return 補足説明
     */
    public String getDescription() {
        return description;
    }

    /**
     * 補足説明を設定する。
     *
     * @param description
     *     補足説明
     */
    public void setDescription(String description) {
        this.description = description;
    }

    /**
     * 表示フラグを返す。
     *
     * @return 表示フラグ
     */
    public Boolean getDispFlag() {
        return dispFlag;
    }

    /**
     * 表示フラグを設定する。
     *
     * @param dispFlag
     *     表示フラグ
     */
    public void setDispFlag(Boolean dispFlag) {
        this.dispFlag = dispFlag;
    }

    /**
     * 表示順を返す。
     *
     * @return 表示順
     */
    public Integer getDispOrder() {
        return dispOrder;
    }

    /**
     * 表示順を設定する。
     *
     * @param dispOrder
     *     表示順
     */
    public void setDispOrder(Integer dispOrder) {
        this.dispOrder = dispOrder;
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
