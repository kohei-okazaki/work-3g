package jp.co.ha.root.contents.user.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.web.form.BaseApiResponse;
import jp.co.ha.root.base.BaseRootApiResponse;

/**
 * ユーザ登録APIレスポンスクラス
 *
 * @version 1.0.0
 */
public class UserEntryApiResponse extends BaseRootApiResponse implements BaseApiResponse {

    /** 管理者サイトユーザログイン情報ID */
    @JsonProperty("seq_login_id")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long seqLoginId;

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

}
