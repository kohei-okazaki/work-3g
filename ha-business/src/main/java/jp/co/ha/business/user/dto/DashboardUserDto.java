package jp.co.ha.business.user.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import jp.co.ha.common.log.annotation.Mask;

/**
 * ダッシュボード利用者の登録内容と設定変更内容を保持する。
 *
 * @version 1.0.0
 */
public class DashboardUserDto {

    /** ユーザID */
    private Long seqUserId;
    /** 確認済みのパスワード情報 */
    @Mask
    private DashboardUserPassword password;
    /** 備考 */
    private String remarks;
    /** 削除フラグ */
    private Boolean deleteFlag;
    /** メールアドレス */
    @Mask
    private String mailAddress;
    /** パスワード有効期限 */
    private LocalDate passwordExpire;
    /** 性別 */
    private String genderType;
    /** 誕生日 */
    private LocalDate birthDate;
    /** ヘッダーフラグ */
    private Boolean headerFlag;
    /** フッターフラグ */
    private Boolean footerFlag;
    /** マスクフラグ */
    private Boolean maskFlag;
    /** 囲い文字利用フラグ */
    private Boolean enclosureCharFlag;
    /** 目標体重 */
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

    /**
     * ユーザIDを返す
     *
     * @return ユーザID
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
     * パスワードを返す
     *
     * @return ユーザが指定した一般利用者のパスワード
     */
    public DashboardUserPassword getPassword() {
        return password;
    }

    /**
     * パスワードを設定する
     *
     * @param password
     *     パスワード
     */
    public void setPassword(DashboardUserPassword password) {
        this.password = password;
    }

    /**
     * 備考を返す
     *
     * @return ユーザに関する備考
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
     * 削除フラグを返す
     *
     * @return {@code true} の場合は論理削除済み
     */
    public Boolean getDeleteFlag() {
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
     * メールアドレスを返す
     *
     * @return ログインなどに使用するユーザのメールアドレス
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
     * @return 一般利用者のパスワード有効期限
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
     * @return ユーザの性別区分を表すコード文字列
     */
    public String getGenderType() {
        return genderType;
    }

    /**
     * 性別を設定する
     *
     * @param genderType
     *     性別
     */
    public void setGenderType(String genderType) {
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
     * ヘッダーフラグを返す
     *
     * @return ヘッダーフラグ。健康情報ファイルの先頭に列名を出力するか
     */
    public Boolean getHeaderFlag() {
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
     * @return フッターフラグ。健康情報ファイルの末尾に列名を出力するか
     */
    public Boolean getFooterFlag() {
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
     * @return マスクフラグ。健康情報ファイルの出力値をマスクするか
     */
    public Boolean getMaskFlag() {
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
     * @return 囲い文字利用フラグ。CSVの各項目に囲み文字を付けるか
     */
    public Boolean getEnclosureCharFlag() {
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

    /**
     * 目標体重を返す
     *
     * @return ユーザが健康目標に設定した体重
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

}
