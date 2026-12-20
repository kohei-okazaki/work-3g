package jp.co.ha.dashboard.login.form;

import jakarta.validation.constraints.NotBlank;

import jp.co.ha.common.log.annotation.Mask;
import jp.co.ha.common.validator.LengthMode;
import jp.co.ha.common.validator.annotation.Length;
import jp.co.ha.common.validator.annotation.MailAddress;
import jp.co.ha.common.validator.annotation.Password;
import jp.co.ha.common.web.form.BaseForm;

/**
 * ログインフォームクラス
 *
 * @version 1.0.0
 */
public class LoginForm implements BaseForm {

    /** メールアドレス */
    @NotBlank(message = "メールアドレスが未入力です")
    @Length(length = 64, mode = LengthMode.LESS_EQUAL, message = "メールアドレスは64桁以下で入力してください")
    @MailAddress(message = "メールアドレス形式ではありません")
    private String mailAddress;
    /** パスワード */
    @Mask
    @NotBlank(message = "パスワードが未入力です")
    @Password(current = true, message = "パスワードは72文字以内で入力してください")
    private String password;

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
     * パスワード を返す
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

}
