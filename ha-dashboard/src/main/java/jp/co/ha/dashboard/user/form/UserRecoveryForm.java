package jp.co.ha.dashboard.user.form;

import jakarta.validation.constraints.NotBlank;

import jp.co.ha.common.log.annotation.Mask;
import jp.co.ha.common.validator.annotation.Password;

/**
 * 回復対象が確定した後、新しいパスワードとその確認値だけを受け取るフォーム。
 *
 * @version 1.0.0
 */
public class UserRecoveryForm {

    /** パスワード */
    @Mask
    @NotBlank(message = "パスワードが未入力です")
    @Password
    private String password;
    /** 確認用パスワード */
    @Mask
    @NotBlank(message = "確認用パスワードが未入力です")
    @Password
    private String confirmPassword;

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
     * 確認用パスワードを返す
     *
     * @return 確認用パスワード
     */
    public String getConfirmPassword() {
        return confirmPassword;
    }

    /**
     * 確認用パスワードを設定する
     *
     * @param confirmPassword
     *     確認用パスワード
     */
    public void setConfirmPassword(String confirmPassword) {
        this.confirmPassword = confirmPassword;
    }

}
