package jp.co.ha.root.contents.user.request;

import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.log.annotation.Mask;
import jp.co.ha.common.validator.annotation.Required;
import jp.co.ha.common.web.form.BaseApiRequest;
import jp.co.ha.root.base.BaseRootApiRequest;

/**
 * ユーザ登録APIリクエストクラス
 *
 * @version 1.0.0
 */
public class UserEntryApiRequest extends BaseRootApiRequest implements BaseApiRequest {

    /** 新規管理者のパスワード。ログでは固定文字列に置き換える。 */
    @Mask
    @JsonProperty("password")
    @Required(message = "password is required")
    private String password;
    /** 入力の一致確認に使うパスワード。ログでは固定文字列に置き換える。 */
    @Mask
    @JsonProperty("conf_password")
    @Required(message = "conf_password is required")
    private String confPassword;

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
    public String getConfPassword() {
        return confPassword;
    }

    /**
     * 確認用パスワードを設定する
     *
     * @param confPassword
     *     確認用パスワード
     */
    public void setConfPassword(String confPassword) {
        this.confPassword = confPassword;
    }

}
