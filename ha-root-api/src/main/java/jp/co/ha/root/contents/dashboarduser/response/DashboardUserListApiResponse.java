package jp.co.ha.root.contents.dashboarduser.response;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.web.form.BaseApiResponse;
import jp.co.ha.common.web.form.JsonEntity;
import jp.co.ha.root.base.BaseRootApiResponse;

/**
 * 一般利用者情報一覧APIレスポンスクラス
 *
 * @version 1.0.0
 */
public class DashboardUserListApiResponse extends BaseRootApiResponse
        implements BaseApiResponse {

    /** 一般利用者情報リスト */
    @JsonProperty("user_list")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<DashboardUserResponse> dashboardUserResponseList;

    /**
     * 一般利用者情報リストを返す
     *
     * @return 一般利用者情報リスト
     */
    public List<DashboardUserResponse> getDashboardUserResponseList() {
        return dashboardUserResponseList == null ? null : new ArrayList<>(dashboardUserResponseList);
    }

    /**
     * 一般利用者情報リストを設定する
     *
     * @param dashboardUserResponseList
     *     一般利用者情報リスト
     */
    public void setDashboardUserResponseList(List<DashboardUserResponse> dashboardUserResponseList) {
        this.dashboardUserResponseList = dashboardUserResponseList == null ? null : new ArrayList<>(dashboardUserResponseList);
    }

    /**
     * 一般利用者情報
     *
     * @version 1.0.0
     */
    public static class DashboardUserResponse extends JsonEntity {

        /** 一般利用者ID */
        @JsonProperty("seq_user_id")
        private Long seqUserId;
        /** メールアドレス */
        @JsonProperty("mail_address")
        private String mailAddress;
        /** 削除フラグ */
        @JsonProperty("delete_flag")
        private String deleteFlag;
        /** パスワード有効期限 */
        @JsonProperty("password_expire")
        @JsonFormat(pattern = "yyyy/MM/dd", timezone = "Asia/Tokyo")
        private LocalDate passwordExpire;
        /** 備考 */
        @JsonProperty("remarks")
        private String remarks;
        /** APIキー */
        @JsonProperty("api_key")
        private String apiKey;
        /** 登録日時 */
        @JsonProperty("reg_date")
        @JsonFormat(pattern = "yyyy/MM/dd HH:mm:ss", timezone = "Asia/Tokyo")
        private LocalDateTime regDate;
        /** 更新日時 */
        @JsonProperty("update_date")
        @JsonFormat(pattern = "yyyy/MM/dd HH:mm:ss", timezone = "Asia/Tokyo")
        private LocalDateTime updateDate;
        /** ヘッダーフラグ */
        @JsonProperty("header_flag")
        private String headerFlag;
        /** フッターフラグ */
        @JsonProperty("footer_flag")
        private String footerFlag;
        /** マスクフラグ */
        @JsonProperty("mask_flag")
        private String maskFlag;
        /** 囲い文字利用フラグ */
        @JsonProperty("enclosure_char_flag")
        private String enclosureCharFlag;

        /**
         * 一般利用者IDを返す
         *
         * @return 一般利用者ID
         */
        public Long getSeqUserId() {
            return seqUserId;
        }

        /**
         * 一般利用者IDを設定する
         *
         * @param seqUserId
         *     一般利用者ID
         */
        public void setSeqUserId(Long seqUserId) {
            this.seqUserId = seqUserId;
        }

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
         * 削除フラグを返す
         *
         * @return 削除フラグ
         */
        public String getDeleteFlag() {
            return deleteFlag;
        }

        /**
         * 削除フラグを設定する
         *
         * @param deleteFlag
         *     削除フラグ
         */
        public void setDeleteFlag(String deleteFlag) {
            this.deleteFlag = deleteFlag;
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

        /**
         * 備考を返す
         *
         * @return 備考
         */
        public String getRemarks() {
            return remarks;
        }

        /**
         * 備考を設定する
         *
         * @param remarks
         *     備考
         */
        public void setRemarks(String remarks) {
            this.remarks = remarks;
        }

        /**
         * APIキーを返す
         *
         * @return APIキー
         */
        public String getApiKey() {
            return apiKey;
        }

        /**
         * APIキーを設定する
         *
         * @param apiKey
         *     APIキー
         */
        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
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

        /**
         * ヘッダーフラグを返す
         *
         * @return ヘッダーフラグ
         */
        public String getHeaderFlag() {
            return headerFlag;
        }

        /**
         * ヘッダーフラグを設定する
         *
         * @param headerFlag
         *     ヘッダーフラグ
         */
        public void setHeaderFlag(String headerFlag) {
            this.headerFlag = headerFlag;
        }

        /**
         * フッターフラグを返す
         *
         * @return フッターフラグ
         */
        public String getFooterFlag() {
            return footerFlag;
        }

        /**
         * フッターフラグを設定する
         *
         * @param footerFlag
         *     フッターフラグ
         */
        public void setFooterFlag(String footerFlag) {
            this.footerFlag = footerFlag;
        }

        /**
         * マスクフラグを返す
         *
         * @return マスクフラグ
         */
        public String getMaskFlag() {
            return maskFlag;
        }

        /**
         * マスクフラグを設定する
         *
         * @param maskFlag
         *     マスクフラグ
         */
        public void setMaskFlag(String maskFlag) {
            this.maskFlag = maskFlag;
        }

        /**
         * 囲い文字利用フラグを返す
         *
         * @return 囲い文字利用フラグ
         */
        public String getEnclosureCharFlag() {
            return enclosureCharFlag;
        }

        /**
         * 囲い文字利用フラグを設定する
         *
         * @param enclosureCharFlag
         *     囲い文字利用フラグ
         */
        public void setEnclosureCharFlag(String enclosureCharFlag) {
            this.enclosureCharFlag = enclosureCharFlag;
        }

    }

}
