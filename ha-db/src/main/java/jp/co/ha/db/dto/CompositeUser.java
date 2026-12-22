package jp.co.ha.db.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import jp.co.ha.common.db.annotation.Crypt;
import jp.co.ha.common.db.annotation.Entity;
import jp.co.ha.common.log.annotation.Ignore;
import jp.co.ha.common.log.annotation.Mask;

/**
 * ユーザ情報と健康情報ファイル設定の結合結果。検索後に暗号化メールを復号して書き戻すため、setterを保持する。
 *
 * @version 1.0.0
 */
@Entity
public class CompositeUser implements Serializable {

    /** ユーザID。 */
    @Mask
    private Long seqUserId;
    /** Javaの直列化形式の互換性を判定するためのバージョン識別子。 */
    @Ignore
    private static final long serialVersionUID = 1L;
    /** パスワード */
    @Mask
    private String password;
    /** 削除フラグ */
    private Boolean deleteFlag;
    /** 備考 */
    @Mask
    private String remarks;
    /** メールアドレス */
    @Mask
    @Crypt
    private String mailAddress;
    /** パスワード有効期限 */
    private LocalDate passwordExpire;
    /** 性別 */
    @Mask
    private int genderType;
    /** 誕生日 */
    @Mask
    private LocalDate birthDate;
    /** 目標体重 */
    @Mask
    private BigDecimal goalWeight;

    /** 目標体脂肪率 */
    @Mask
    private BigDecimal goalBodyFatPercentage;

    /** 目標筋肉量 */
    @Mask
    private BigDecimal goalMuscleMass;

    /** 目標腹囲 */
    @Mask
    private BigDecimal goalWaistCircumference;
    /** 登録日時 */
    private LocalDateTime regDate;
    /** 更新日時 */
    private LocalDateTime updateDate;
    /** ヘッダーフラグ */
    private Boolean headerFlag;
    /** フッターフラグ */
    private Boolean footerFlag;
    /** マスクフラグ */
    private Boolean maskFlag;
    /** 囲い文字利用フラグ */
    private Boolean enclosureCharFlag;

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
     * パスワードを返す
     *
     * @return ユーザのログインに使用するパスワード
     */
    public String getPassword() {
        return password;
    }

    /**
     * パスワードを設定する
     *
     * @param password
     *     パスワード
     */
    public void setPassword(String password) {
        this.password = password;
    }

    /**
     * 削除フラグを返す
     *
     * @return ユーザの削除状態を表すフラグ
     */
    public Boolean isDeleteFlag() {
        return deleteFlag;
    }

    /**
     * 削除フラグを設定する
     *
     * @param deleteFlag
     *     削除フラグ
     */
    public void setDeleteFlag(Boolean deleteFlag) {
        this.deleteFlag = deleteFlag;
    }

    /**
     * 備考を返す
     *
     * @return ユーザに登録された備考
     */
    public String getRemarks() {
        return remarks;
    }

    /**
     * 備考を設定する
     *
     * @param remarks
     *     備考
     */
    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }

    /**
     * メールアドレスを返す
     *
     * @return ユーザに登録されたメールアドレス
     */
    public String getMailAddress() {
        return mailAddress;
    }

    /**
     * メールアドレスを設定する
     *
     * @param mailAddress
     *     メールアドレス
     */
    public void setMailAddress(String mailAddress) {
        this.mailAddress = mailAddress;
    }

    /**
     * パスワード有効期限を返す
     *
     * @return ユーザのパスワード有効期限
     */
    public LocalDate getPasswordExpire() {
        return passwordExpire;
    }

    /**
     * パスワード有効期限を設定する
     *
     * @param passwordExpire
     *     パスワード有効期限
     */
    public void setPasswordExpire(LocalDate passwordExpire) {
        this.passwordExpire = passwordExpire;
    }

    /**
     * 性別を返す
     *
     * @return ユーザの性別を表す区分値
     */
    public int getGenderType() {
        return genderType;
    }

    /**
     * 性別を設定する
     *
     * @param genderType
     *     性別
     */
    public void setGenderType(int genderType) {
        this.genderType = genderType;
    }

    /**
     * 誕生日を返す
     *
     * @return ユーザの誕生日
     */
    public LocalDate getBirthDate() {
        return birthDate;
    }

    /**
     * 誕生日を設定する
     *
     * @param birthDate
     *     誕生日
     */
    public void setBirthDate(LocalDate birthDate) {
        this.birthDate = birthDate;
    }

    /**
     * 目標体重を返す
     *
     * @return ユーザが設定した目標体重
     */
    public BigDecimal getGoalWeight() {
        return goalWeight;
    }

    /**
     * 目標体重を設定する
     *
     * @param goalWeight
     *     目標体重
     */
    public void setGoalWeight(BigDecimal goalWeight) {
        this.goalWeight = goalWeight;
    }

    /**
     * 目標体脂肪率を返す。
     *
     * @return 目標体脂肪率、未登録時はnull
     */
    public BigDecimal getGoalBodyFatPercentage() {
        return goalBodyFatPercentage;
    }

    /**
     * 目標体脂肪率を設定する。
     *
     * @param goalBodyFatPercentage
     *     目標体脂肪率、未登録時はnull
     */
    public void setGoalBodyFatPercentage(BigDecimal goalBodyFatPercentage) {
        this.goalBodyFatPercentage = goalBodyFatPercentage;
    }


    /**
     * 目標筋肉量を返す。
     *
     * @return 目標筋肉量、未登録時はnull
     */
    public BigDecimal getGoalMuscleMass() {
        return goalMuscleMass;
    }

    /**
     * 目標筋肉量を設定する。
     *
     * @param goalMuscleMass
     *     目標筋肉量、未登録時はnull
     */
    public void setGoalMuscleMass(BigDecimal goalMuscleMass) {
        this.goalMuscleMass = goalMuscleMass;
    }


    /**
     * 目標腹囲を返す。
     *
     * @return 目標腹囲、未登録時はnull
     */
    public BigDecimal getGoalWaistCircumference() {
        return goalWaistCircumference;
    }

    /**
     * 目標腹囲を設定する。
     *
     * @param goalWaistCircumference
     *     目標腹囲、未登録時はnull
     */
    public void setGoalWaistCircumference(BigDecimal goalWaistCircumference) {
        this.goalWaistCircumference = goalWaistCircumference;
    }

    /**
     * 登録日時を返す
     *
     * @return ユーザの登録日時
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
     * @return ユーザの更新日時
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

    /**
     * ヘッダーフラグを返す
     *
     * @return ヘッダーフラグ。健康情報ファイルにヘッダを含めるかどうか
     */
    public Boolean isHeaderFlag() {
        return headerFlag;
    }

    /**
     * ヘッダーフラグを設定する
     *
     * @param headerFlag
     *     ヘッダーフラグ
     */
    public void setHeaderFlag(Boolean headerFlag) {
        this.headerFlag = headerFlag;
    }

    /**
     * フッターフラグを返す
     *
     * @return フッターフラグ。健康情報ファイルにフッタを含めるかどうか
     */
    public Boolean isFooterFlag() {
        return footerFlag;
    }

    /**
     * フッターフラグを設定する
     *
     * @param footerFlag
     *     フッターフラグ
     */
    public void setFooterFlag(Boolean footerFlag) {
        this.footerFlag = footerFlag;
    }

    /**
     * マスクフラグを返す
     *
     * @return マスクフラグ。健康情報ファイルにマスク処理を適用するかどうか
     */
    public Boolean isMaskFlag() {
        return maskFlag;
    }

    /**
     * マスクフラグを設定する
     *
     * @param maskFlag
     *     マスクフラグ
     */
    public void setMaskFlag(Boolean maskFlag) {
        this.maskFlag = maskFlag;
    }

    /**
     * 囲い文字利用フラグを返す
     *
     * @return 囲い文字利用フラグ。健康情報ファイルで項目の囲み文字を使用するかどうか
     */
    public Boolean isEnclosureCharFlag() {
        return enclosureCharFlag;
    }

    /**
     * 囲い文字利用フラグを設定する
     *
     * @param enclosureCharFlag
     *     囲い文字利用フラグ
     */
    public void setEnclosureCharFlag(Boolean enclosureCharFlag) {
        this.enclosureCharFlag = enclosureCharFlag;
    }

}
