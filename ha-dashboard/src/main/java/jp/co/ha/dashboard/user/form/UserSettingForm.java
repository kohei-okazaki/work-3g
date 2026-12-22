package jp.co.ha.dashboard.user.form;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import org.springframework.format.annotation.DateTimeFormat;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jp.co.ha.business.dto.BodyComposition;
import jp.co.ha.common.log.annotation.Mask;
import jp.co.ha.common.type.RegexType;
import jp.co.ha.common.validator.LengthMode;
import jp.co.ha.common.validator.annotation.Decimal;
import jp.co.ha.common.validator.annotation.Flag;
import jp.co.ha.common.validator.annotation.Length;
import jp.co.ha.common.validator.annotation.MailAddress;
import jp.co.ha.common.validator.annotation.Password;
import jp.co.ha.common.validator.annotation.Past;
import jp.co.ha.common.validator.annotation.Pattern;
import jp.co.ha.common.web.form.BaseForm;

/**
 * ユーザ設定画面フォームクラス
 *
 * @version 1.0.0
 */
public class UserSettingForm implements BaseForm {

    /** 変更時に本人を確認するための現パスワード */
    @Mask
    @NotBlank(message = "現在のパスワードが未入力です")
    @Password(current = true, message = "現在のパスワードを確認してください")
    private String currentPassword;
    /** パスワード */
    @Mask
    @NotBlank(message = "パスワードが未入力です")
    @Password
    private String password;
    /** 削除フラグ */
    @NotBlank(message = "削除フラグが未入力です")
    @Pattern(regixPattern = RegexType.HALF_NUMBER, message = "削除フラグが半角数字でありません")
    @Flag(message = "削除フラグの値が不正です")
    private String deleteFlag;
    /** 備考 */
    @Length(length = 256, mode = LengthMode.LESS_EQUAL, message = "備考は256桁以下で入力してください")
    private String remarks;
    /** メールアドレス */
    @Mask
    @NotBlank(message = "メールアドレスが未入力です")
    @MailAddress(message = "メールアドレス形式ではありません")
    private String mailAddress;
    /** 性別 */
    @NotBlank(message = "性別が未入力です")
    @Pattern(regixPattern = RegexType.HALF_NUMBER, message = "削除フラグが半角数字でありません")
    private String genderType;
    /** 誕生日 */
    @NotNull(message = "誕生日が未入力です")
    @Past(message = "誕生日は過去日を指定して下さい")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate birthDate;
    /** 目標体重 */
    @NotNull(message = "目標体重が未入力です")
    @Decimal(min = "1", max = "999", message = "目標体重は1kg～999kgまでの範囲が指定可能です")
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
    /** ヘッダーフラグ */
    @NotBlank(message = "ヘッダ利用有無フラグが未入力です")
    @Flag(message = "ヘッダ利用有無フラグの値が不正です")
    private String headerFlag;
    /** フッターフラグ */
    @NotBlank(message = "フッタ利用有無フラグが未入力です")
    @Flag(message = "フッタ利用有無フラグの値が不正です")
    private String footerFlag;
    /** マスクフラグ */
    @NotBlank(message = "マスク利用有無フラグが未入力です")
    @Flag(message = "マスク利用有無フラグの値が不正です")
    private String maskFlag;
    /** 囲い文字利用フラグ */
    @NotBlank(message = "囲み文字利用有無フラグが未入力です")
    @Flag(message = "囲み文字利用有無フラグの値が不正です")
    private String enclosureCharFlag;

    /**
     * 変更前の本人確認に使う入力を取得する。
     *
     * @return 現在のパスワード
     */
    public String getCurrentPassword() {
        return currentPassword;
    }

    /**
     * 本人確認用の入力を設定する。
     *
     * @param currentPassword
     *     現在のパスワード
     */
    public void setCurrentPassword(String currentPassword) {
        this.currentPassword = currentPassword;
    }

    /**
     * パスワードを返す
     *
     * @return パスワード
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
     * @return 削除フラグ
     */
    public String getDeleteFlag() {
        return deleteFlag;
    }

    /**
     * 削除フラグを設定する
     *
     * @param deleteFlag
     *     削除フラグ
     */
    public void setDeleteFlag(String deleteFlag) {
        this.deleteFlag = deleteFlag;
    }

    /**
     * 備考を返す
     *
     * @return 備考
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
     * @return メールアドレス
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
     * 性別を返す
     *
     * @return 性別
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
     * @return 誕生日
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
     * @return 目標体重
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
     * 体組成の入力値を検証する。
     *
     * @return 未登録または登録可能ならtrue
     */
    @JsonIgnore
    @AssertTrue(message = "体脂肪率は0超100未満、筋肉量は体重以下、各項目は1000未満の正数で小数3桁以内にしてください")
    public boolean isCompositionValid() {
        return new BodyComposition(goalBodyFatPercentage, goalMuscleMass, goalWaistCircumference)
                .validFor(goalWeight);
    }

    /**
     * ヘッダーフラグを返す
     *
     * @return ヘッダーフラグ
     */
    public String getHeaderFlag() {
        return headerFlag;
    }

    /**
     * ヘッダーフラグを設定する
     *
     * @param headerFlag
     *     ヘッダーフラグ
     */
    public void setHeaderFlag(String headerFlag) {
        this.headerFlag = headerFlag;
    }

    /**
     * フッターフラグを返す
     *
     * @return フッターフラグ
     */
    public String getFooterFlag() {
        return footerFlag;
    }

    /**
     * フッターフラグを設定する
     *
     * @param footerFlag
     *     フッターフラグ
     */
    public void setFooterFlag(String footerFlag) {
        this.footerFlag = footerFlag;
    }

    /**
     * マスクフラグを返す
     *
     * @return マスクフラグ
     */
    public String getMaskFlag() {
        return maskFlag;
    }

    /**
     * マスクフラグを設定する
     *
     * @param maskFlag
     *     マスクフラグ
     */
    public void setMaskFlag(String maskFlag) {
        this.maskFlag = maskFlag;
    }

    /**
     * 囲い文字利用フラグを返す
     *
     * @return 囲い文字利用フラグ
     */
    public String getEnclosureCharFlag() {
        return enclosureCharFlag;
    }

    /**
     * 囲い文字利用フラグを設定する
     *
     * @param enclosureCharFlag
     *     囲い文字利用フラグ
     */
    public void setEnclosureCharFlag(String enclosureCharFlag) {
        this.enclosureCharFlag = enclosureCharFlag;
    }

}
