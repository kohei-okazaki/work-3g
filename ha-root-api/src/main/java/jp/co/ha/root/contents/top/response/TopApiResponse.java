package jp.co.ha.root.contents.top.response;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.log.annotation.Mask;
import jp.co.ha.common.web.form.BaseApiResponse;
import jp.co.ha.common.web.form.JsonEntity;
import jp.co.ha.root.base.BaseRootApiResponse;

/**
 * 運用概要の各取得 API が設定した項目だけを返す応答。
 *
 * @version 1.0.0
 */
public class TopApiResponse extends BaseRootApiResponse implements BaseApiResponse {

    /** 運用履歴の日本時間の表示形式 */
    private static final String DATE_TIME = "yyyy/MM/dd HH:mm:ss";

    /** 健康情報登録グラフ情報リスト */
    @JsonProperty("health_info_reg_graph_list")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<RegGraph> healthInfoRegGraphList;
    /** 一般利用者登録グラフ情報リスト */
    @JsonProperty("user_reg_graph_list")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<RegGraph> dashboardUserRegGraphList;
    /** 日ごとの通信件数 */
    @JsonProperty("api_log_graph_list")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<RegGraph> apiLogGraphList;
    /** 未削除の一般利用者総数 */
    @JsonProperty("dashboard_user_count")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long dashboardUserCount;
    /** 当日に登録した健康情報の件数 */
    @JsonProperty("health_info_count")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long healthInfoCount;
    /** 当日に送信した API エラーの件数 */
    @JsonProperty("api_error_count")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long apiErrorCount;
    /** 当日に異常終了したジョブの実行件数 */
    @JsonProperty("failed_job_count")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long failedJobCount;
    /** 問い合わせの概要 */
    @JsonProperty("inquiry_list")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Mask
    private List<Inquiry> inquiryList;
    /** ジョブ実行の概要 */
    @JsonProperty("job_list")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<Job> jobList;
    /** エラーが確定した通信の概要 */
    @JsonProperty("api_error_list")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<ApiError> apiErrorList;

    /**
     * 要求を送信した日ごとの通信件数を返す。
     *
     * @return 要求を送信した日ごとの通信件数。未取得の場合は null
     */
    public List<RegGraph> getApiLogGraphList() {
        return apiLogGraphList == null ? null : List.copyOf(apiLogGraphList);
    }

    /**
     * 一般利用者総数を返す。
     *
     * @return 一般利用者総数。未取得の場合は null
     */
    public Long getDashboardUserCount() {
        return dashboardUserCount;
    }

    /**
     * 本日の健康情報登録件数を返す。
     *
     * @return 本日の健康情報登録件数。未取得の場合は null
     */
    public Long getHealthInfoCount() {
        return healthInfoCount;
    }

    /**
     * 本日の API エラー件数を返す。
     *
     * @return 本日の API エラー件数。未取得の場合は null
     */
    public Long getApiErrorCount() {
        return apiErrorCount;
    }

    /**
     * 本日のバッチ異常終了件数を返す。
     *
     * @return 本日のバッチ異常終了件数。未取得の場合は null
     */
    public Long getFailedJobCount() {
        return failedJobCount;
    }

    /**
     * 最新の問い合わせの概要を返す。
     *
     * @return 最新の問い合わせの概要。未取得の場合は null
     */
    public List<Inquiry> getInquiryList() {
        return inquiryList == null ? null : List.copyOf(inquiryList);
    }

    /**
     * 直近のジョブ実行の概要を返す。
     *
     * @return 直近のジョブ実行の概要。未取得の場合は null
     */
    public List<Job> getJobList() {
        return jobList == null ? null : List.copyOf(jobList);
    }

    /**
     * 最新の API エラーの概要を返す。
     *
     * @return 最新の API エラーの概要。未取得の場合は null
     */
    public List<ApiError> getApiErrorList() {
        return apiErrorList == null ? null : List.copyOf(apiErrorList);
    }

    /**
     * API 通信グラフを設定する。
     *
     * @param apiLogGraphList
     *     要求を送信した日ごとの件数
     */
    public void setApiLogGraphList(List<RegGraph> apiLogGraphList) {
        this.apiLogGraphList = List.copyOf(apiLogGraphList);
    }

    /**
     * 集計に成功したときだけ全指標を設定する。
     *
     * @param dashboardUserCount
     *     一般利用者総数
     * @param healthInfoCount
     *     本日の健康情報登録件数
     * @param apiErrorCount
     *     本日の API エラー件数
     * @param failedJobCount
     *     本日のバッチ異常終了件数
     */
    public void setSummary(long dashboardUserCount, long healthInfoCount, long apiErrorCount, long failedJobCount) {
        this.dashboardUserCount = dashboardUserCount;
        this.healthInfoCount = healthInfoCount;
        this.apiErrorCount = apiErrorCount;
        this.failedJobCount = failedJobCount;
    }

    /**
     * 各一覧で取得した概要を検索結果の順序で設定する。
     *
     * @param inquiries
     *     問い合わせの概要
     * @param jobs
     *     ジョブ実行の概要
     * @param errors
     *     API エラーの概要
     */
    public void setRecent(List<Inquiry> inquiries, List<Job> jobs, List<ApiError> errors) {
        this.inquiryList = List.copyOf(inquiries);
        this.jobList = List.copyOf(jobs);
        this.apiErrorList = List.copyOf(errors);
    }

    /**
     * 健康情報登録グラフ情報リストを返す
     *
     * @return 健康情報登録グラフ情報リスト
     */
    public List<RegGraph> getHealthInfoRegGraphList() {
        return healthInfoRegGraphList;
    }

    /**
     * 健康情報登録グラフ情報リストを設定する
     *
     * @param healthInfoRegGraphList
     *     健康情報登録グラフ情報リスト
     */
    public void setHealthInfoRegGraphList(List<RegGraph> healthInfoRegGraphList) {
        this.healthInfoRegGraphList = healthInfoRegGraphList;
    }

    /**
     * 一般利用者登録グラフ情報リストを返す
     *
     * @return 一般利用者登録グラフ情報リスト
     */
    public List<RegGraph> getDashboardUserRegGraphList() {
        return dashboardUserRegGraphList == null ? null : new ArrayList<>(dashboardUserRegGraphList);
    }

    /**
     * 一般利用者登録グラフ情報リストを設定する
     *
     * @param dashboardUserRegGraphList
     *     一般利用者登録グラフ情報リスト
     */
    public void setDashboardUserRegGraphList(List<RegGraph> dashboardUserRegGraphList) {
        this.dashboardUserRegGraphList = dashboardUserRegGraphList == null ? null : new ArrayList<>(dashboardUserRegGraphList);
    }

    @Override
    public String toString() {
        return "TopApiResponse[****]";
    }

    /**
     * 本文・利用者情報を含まない問い合わせの概要。
     *
     * @param seqInquiryMngId
     *     管理 ID
     * @param title
     *     タイトル
     * @param status
     *     対応状態
     * @param regDate
     *     登録日時
     * @version 1.0.0
     */
    public record Inquiry(@JsonProperty("seq_inquiry_mng_id") Long seqInquiryMngId,
            @Mask String title, InquiryStatus status,
            @JsonProperty("reg_date") @JsonFormat(pattern = DATE_TIME) LocalDateTime regDate) {

        @Override
        public String toString() {
            return "Inquiry[****]";
        }
    }

    /**
     * 問い合わせの対応状態。
     *
     * @param label
     *     状態名。有効なマスタがなければ null
     * @param value
     *     状態コード
     * @version 1.0.0
     */
    public record InquiryStatus(String label, String value) {
    }

    /**
     * パラメーターを含まないジョブ実行の概要。
     *
     * @param jobName
     *     ジョブ名
     * @param status
     *     実行状態。未設定なら null
     * @param startTime
     *     開始日時。未開始なら null
     * @param endTime
     *     終了日時。未終了なら null
     * @version 1.0.0
     */
    public record Job(@JsonProperty("job_name") String jobName, String status,
            @JsonProperty("start_time") @JsonFormat(pattern = DATE_TIME) LocalDateTime startTime,
            @JsonProperty("end_time") @JsonFormat(pattern = DATE_TIME) LocalDateTime endTime) {
    }

    /**
     * 本文や URL を含まない API エラーの概要。
     *
     * @param apiName
     *     API 名
     * @param httpMethod
     *     HTTP メソッド
     * @param httpStatus
     *     独自コードも含めた HTTP ステータス
     * @param requestDate
     *     要求の送信日時
     * @version 1.0.0
     */
    public record ApiError(@JsonProperty("api_name") String apiName,
            @JsonProperty("http_method") String httpMethod,
            @JsonProperty("http_status") Integer httpStatus,
            @JsonProperty("request_date") @JsonFormat(pattern = DATE_TIME) LocalDateTime requestDate) {
    }

    /**
     * 登録数と API 通信件数の日別グラフ情報。
     *
     * @version 1.0.0
     */
    public static class RegGraph extends JsonEntity {

        /** 登録件数 */
        @JsonProperty("count")
        private Integer count;
        /** 登録日 */
        @JsonProperty("date")
        @JsonFormat(pattern = "yyyy/MM/dd", timezone = "Asia/Tokyo")
        private LocalDate date;

        /**
         * 登録件数を返す
         *
         * @return 登録件数
         */
        public Integer getCount() {
            return count;
        }

        /**
         * 登録件数を設定する
         *
         * @param count
         *     登録件数
         */
        public void setCount(Integer count) {
            this.count = count;
        }

        /**
         * 登録日を返す
         *
         * @return 登録日
         */
        public LocalDate getDate() {
            return date;
        }

        /**
         * 登録日を設定する
         *
         * @param date
         *     登録日
         */
        public void setDate(LocalDate date) {
            this.date = date;
        }

    }
}
