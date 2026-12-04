package jp.co.ha.root.contents.tools.response;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.web.form.BaseApiResponse;
import jp.co.ha.common.web.form.JsonEntity;
import jp.co.ha.root.base.BaseRootApiResponse;

/**
 * 権限マスタリスト取得APIレスポンスクラス
 *
 * @version 1.0.0
 */
public class RoleMtListApiResponse extends BaseRootApiResponse
        implements BaseApiResponse {

    /** 権限リスト */
    @JsonProperty("roles")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<Role> roles;

    /**
     * 権限リストを返す
     *
     * @return 権限リスト
     */
    public List<Role> getRoles() {
        return roles;
    }

    /**
     * 権限リストを設定する
     *
     * @param roles
     *     権限リスト
     */
    public void setRoles(List<Role> roles) {
        this.roles = roles;
    }

    /**
     * ユーザ権限情報
     *
     * @version 1.0.0
     */
    public static class Role extends JsonEntity {

        /** 権限名 */
        @JsonProperty("label")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private String label;
        /** 管理者の権限区分を選択する際の識別コード */
        @JsonProperty("value")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private String value;

        /**
         * 権限名を返す
         *
         * @return 権限名
         */
        public String getLabel() {
            return label;
        }

        /**
         * 権限名を設定する
         *
         * @param label
         *     権限名
         */
        public void setLabel(String label) {
            this.label = label;
        }

        /**
         * 管理者の権限区分のコードを返す。
         *
         * @return 権限を識別するコード
         */
        public String getValue() {
            return value;
        }

        /**
         * 管理者の権限区分のコードを設定する。
         *
         * @param value
         *     管理者の権限区分の識別コード
         */
        public void setValue(String value) {
            this.value = value;
        }

    }
}
