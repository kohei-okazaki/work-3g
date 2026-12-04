package jp.co.ha.root.contents.tools.response;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.web.form.BaseApiResponse;
import jp.co.ha.common.web.form.JsonEntity;
import jp.co.ha.root.base.BaseRootApiResponse;

/**
 * 問い合わせステータスマスタリスト取得APIレスポンスクラス
 *
 * @version 1.0.0
 */
public class InquiryStatusMtListApiResponse extends BaseRootApiResponse
        implements BaseApiResponse {

    /** 問い合わせステータスリスト */
    @JsonProperty("statuses")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<Status> statuses;

    /**
     * 問い合わせステータスリストを返す
     *
     * @return 問い合わせステータスリスト
     */
    public List<Status> getStatuses() {
        return statuses;
    }

    /**
     * 問い合わせステータスリストを設定する
     *
     * @param statuses
     *     問い合わせステータスリスト
     */
    public void setStatuses(List<Status> statuses) {
        this.statuses = statuses;
    }

    /**
     * 問い合わせステータス情報
     *
     * @version 1.0.0
     */
    public static class Status extends JsonEntity {

        /** ステータス名 */
        @JsonProperty("label")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private String label;
        /** 問い合わせ対応状況を選択する際の識別コード */
        @JsonProperty("value")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private String value;

        /**
         * ステータス名を返す
         *
         * @return 権限名
         */
        public String getLabel() {
            return label;
        }

        /**
         * ステータス名を設定する
         *
         * @param label
         *     ステータス名
         */
        public void setLabel(String label) {
            this.label = label;
        }

        /**
         * 問い合わせ対応状況のコードを返す。
         *
         * @return 問い合わせ対応状況を識別するコード
         */
        public String getValue() {
            return value;
        }

        /**
         * 問い合わせ対応状況のコードを設定する。
         *
         * @param value
         *     問い合わせ対応状況の識別コード
         */
        public void setValue(String value) {
            this.value = value;
        }

    }
}
