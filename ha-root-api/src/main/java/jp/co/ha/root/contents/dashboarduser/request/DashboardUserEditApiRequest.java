package jp.co.ha.root.contents.dashboarduser.request;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.validator.annotation.Future;
import jp.co.ha.common.validator.annotation.MailAddress;
import jp.co.ha.common.web.form.BaseApiRequest;
import jp.co.ha.root.base.BaseRootApiRequest;

/**
 * 一般利用者情報編集APIリクエスト
 *
 * @version 1.0.0
 */
public class DashboardUserEditApiRequest extends BaseRootApiRequest implements BaseApiRequest {

    /** メールアドレス */
    @JsonProperty("mail_address")
    @NotBlank(message = "mail_address is required")
    @MailAddress(message = "invalid mail_address format")
    private String mailAddress;
    /** パスワード有効期限 */
    @JsonProperty("password_expire")
    @NotNull(message = "password_expire is required")
    @Future(message = "password_expire is must be future")
    @JsonFormat(pattern = "yyyy/MM/dd", timezone = "Asia/Tokyo")
    private LocalDate passwordExpire;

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
     * パスワード有効期限を返す
     *
     * @return パスワード有効期限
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

}
