package jp.co.ha.root.contents.auth.request;

import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.log.annotation.Mask;
import jp.co.ha.common.web.form.BaseApiRequest;
import jp.co.ha.root.base.BaseRootApiRequest;

/**
 * ログインAPIリクエストクラス
 *
 * @version 1.0.0
 */
public class LoginApiRequest extends BaseRootApiRequest implements BaseApiRequest {

    /** 管理者サイトユーザログイン情報ID */
    @JsonProperty("seq_login_id")
    private Long seqLoginId;
    /** パスワード */
    @JsonProperty("password")
    @Mask
    private String password;

    /**
     * 管理者サイトユーザログイン情報IDを返す
     *
     * @return 管理者サイトユーザログイン情報ID
     */
    public Long getSeqLoginId() {
        return seqLoginId;
    }

    /**
     * 管理者サイトユーザログイン情報IDを設定する
     *
     * @param seqLoginId
     *     管理者サイトユーザログイン情報ID
     */
    public void setSeqLoginId(Long seqLoginId) {
        this.seqLoginId = seqLoginId;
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

}
