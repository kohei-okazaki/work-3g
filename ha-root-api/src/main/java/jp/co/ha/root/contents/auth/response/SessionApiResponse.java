package jp.co.ha.root.contents.auth.response;

import java.util.List;

import org.springframework.security.core.GrantedAuthority;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 画面の再読込と更新要求に必要な情報だけを返す。
 *
 * @param seqLoginId
 *     ログイン前はnull
 * @param roles
 *     現在有効な権限
 * @param csrfToken
 *     更新要求で送るマスク済みトークン
 * @version 1.0.0
 */
public record SessionApiResponse(@JsonProperty("seq_login_id") String seqLoginId,
        List<Role> roles, @JsonProperty("csrf_token") String csrfToken) {

    /**
     * 返却時の権限一覧を変更できない形で保持する。
     *
     * @param seqLoginId
     *     ログイン前はnull
     * @param roles
     *     現在有効な権限
     * @param csrfToken
     *     更新要求で送るマスク済みトークン
     */
    public SessionApiResponse {
        roles = List.copyOf(roles);
    }

    /**
     * 認可と画面表示に共通で使用する権限。
     *
     * @param value
     *     権限コード
     * @param label
     *     画面に表示する権限名
     * @version 1.0.0
     */
    public record Role(String value, String label) implements GrantedAuthority {

        /** serialVersionUID */
        private static final long serialVersionUID = 1L;

        @Override
        @JsonIgnore
        public String getAuthority() {
            return value;
        }
    }

    @Override
    public String toString() {
        return "SessionApiResponse[****]";
    }
}
