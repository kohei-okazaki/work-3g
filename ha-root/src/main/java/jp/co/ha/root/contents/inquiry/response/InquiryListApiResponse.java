package jp.co.ha.root.contents.inquiry.response;

import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.web.form.BaseApiResponse;
import jp.co.ha.common.web.form.JsonEntity;
import jp.co.ha.root.base.BaseRootApiResponse;

/**
 * 問い合わせ情報一覧取得APIレスポンス情報
 *
 * @version 1.0.0
 */
public class InquiryListApiResponse extends BaseRootApiResponse
        implements BaseApiResponse {

    /** 問い合わせ情報リスト */
    @JsonProperty("inquiry_list")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<Inquiry> inquiryList;

    /**
     * 問い合わせ情報リストを返す
     *
     * @return 問い合わせ情報リスト
     */
    public List<Inquiry> getInquiryList() {
        return inquiryList;
    }

    /**
     * 問い合わせ情報リストを設定する
     *
     * @param inquiryList
     *     問い合わせ情報リスト
     */
    public void setInquiryList(List<Inquiry> inquiryList) {
        this.inquiryList = inquiryList;
    }

    /**
     * 問い合わせ情報
     *
     * @version 1.0.0
     */
    public static class Inquiry extends JsonEntity {

        /** 問い合わせID */
        @JsonProperty("seq_inquiry_mng_id")
        private long seqInquiryMngId;
        /** ユーザID */
        @JsonProperty("seq_user_id")
        private long seqUserId;
        /** 対応者ログイン情報ID */
        @JsonProperty("responder_login_id")
        private Long seqLoginId;
        /** 問い合わせステータス */
        @JsonProperty("status")
        private Status status;
        /** 問い合わせ種別 */
        @JsonProperty("type")
        private Type type;
        /** 問い合わせのタイトル */
        @JsonProperty("title")
        private String title;
        /** 問い合わせ内容 */
        @JsonProperty("body")
        private String body;
        /** 登録日時 */
        @JsonProperty("reg_date")
        @JsonFormat(pattern = "yyyy/MM/dd HH:mm:ss", timezone = "Asia/Tokyo")
        private LocalDateTime regDate;
        /** 更新日時 */
        @JsonProperty("update_date")
        @JsonFormat(pattern = "yyyy/MM/dd HH:mm:ss", timezone = "Asia/Tokyo")
        private LocalDateTime updateDate;

        /**
         * 問い合わせIDを返す
         *
         * @return 問い合わせID
         */
        public long getSeqInquiryMngId() {
            return seqInquiryMngId;
        }

        /**
         * 問い合わせIDを設定する
         *
         * @param seqInquiryMngId
         *     問い合わせID
         */
        public void setSeqInquiryMngId(long seqInquiryMngId) {
            this.seqInquiryMngId = seqInquiryMngId;
        }

        /**
         * ユーザIDを返す
         *
         * @return ユーザID
         */
        public long getSeqUserId() {
            return seqUserId;
        }

        /**
         * ユーザIDを設定する
         *
         * @param seqUserId
         *     ユーザID
         */
        public void setSeqUserId(long seqUserId) {
            this.seqUserId = seqUserId;
        }

        /**
         * 対応者ログイン情報IDを返す
         *
         * @return 対応者ログイン情報ID
         */
        public Long getSeqLoginId() {
            return seqLoginId;
        }

        /**
         * 対応者ログイン情報IDを設定する
         *
         * @param seqLoginId
         *     対応者ログイン情報ID
         */
        public void setSeqLoginId(Long seqLoginId) {
            this.seqLoginId = seqLoginId;
        }

        /**
         * 問い合わせステータスを返す
         *
         * @return 問い合わせステータス
         */
        public Status getStatus() {
            return status;
        }

        /**
         * 問い合わせステータスを設定する
         *
         * @param status
         *     問い合わせステータス
         */
        public void setStatus(Status status) {
            this.status = status;
        }

        /**
         * 問い合わせ種別を返す
         *
         * @return 問い合わせ種別
         */
        public Type getType() {
            return type;
        }

        /**
         * 問い合わせ種別を設定する
         *
         * @param type
         *     問い合わせ種別
         */
        public void setType(Type type) {
            this.type = type;
        }

        /**
         * 問い合わせのタイトルを返す
         *
         * @return 問い合わせのタイトル
         */
        public String getTitle() {
            return title;
        }

        /**
         * 問い合わせのタイトルを設定する
         *
         * @param title
         *     問い合わせのタイトル
         */
        public void setTitle(String title) {
            this.title = title;
        }

        /**
         * 問い合わせ内容を返す
         *
         * @return 問い合わせの本文
         */
        public String getBody() {
            return body;
        }

        /**
         * 問い合わせ内容を設定する
         *
         * @param body
         *     問い合わせ内容
         */
        public void setBody(String body) {
            this.body = body;
        }

        /**
         * 登録日時を返す
         *
         * @return 登録日時
         */
        public LocalDateTime getRegDate() {
            return regDate;
        }

        /**
         * 登録日時を設定する
         *
         * @param regDate
         *     登録日時
         */
        public void setRegDate(LocalDateTime regDate) {
            this.regDate = regDate;
        }

        /**
         * 更新日時を返す
         *
         * @return 更新日時
         */
        public LocalDateTime getUpdateDate() {
            return updateDate;
        }

        /**
         * 更新日時を設定する
         *
         * @param updateDate
         *     更新日時
         */
        public void setUpdateDate(LocalDateTime updateDate) {
            this.updateDate = updateDate;
        }

    }

    /**
     * 問い合わせステータス情報
     *
     * @version 1.0.0
     */
    public static class Status extends JsonEntity {

        /** 表示名 */
        @JsonProperty("label")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private String label;
        /** 問い合わせ対応状況を識別するコード */
        @JsonProperty("value")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private String value;

        /**
         * 表示名を返す
         *
         * @return 表示名
         */
        public String getLabel() {
            return label;
        }

        /**
         * 表示名を設定する
         *
         * @param label
         *     表示名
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
         *     問い合わせ対応状況を識別するコード
         */
        public void setValue(String value) {
            this.value = value;
        }

    }

    /**
     * 問い合わせタイプ情報
     *
     * @version 1.0.0
     */
    public static class Type extends JsonEntity {

        /** 表示名 */
        @JsonProperty("label")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private String label;
        /** 問い合わせ種別を識別するコード */
        @JsonProperty("value")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private String value;

        /**
         * 表示名を返す
         *
         * @return 表示名
         */
        public String getLabel() {
            return label;
        }

        /**
         * 表示名を設定する
         *
         * @param label
         *     表示名
         */
        public void setLabel(String label) {
            this.label = label;
        }

        /**
         * 問い合わせ種別のコードを返す。
         *
         * @return 問い合わせ種別を識別するコード
         */
        public String getValue() {
            return value;
        }

        /**
         * 問い合わせ種別のコードを設定する。
         *
         * @param value
         *     問い合わせ種別を識別するコード
         */
        public void setValue(String value) {
            this.value = value;
        }

    }

}
