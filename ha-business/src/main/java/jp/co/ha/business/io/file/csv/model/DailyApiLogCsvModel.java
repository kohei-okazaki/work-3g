package jp.co.ha.business.io.file.csv.model;

import org.apache.commons.csv.CSVFormat;

/**
 * 日次API通信ログデータ分析連携CSV Model
 *
 * @version 1.0.0
 */
public class DailyApiLogCsvModel {

    /** バッチで明細より先に出力する列名 */
    public static final String HEADER = CSVFormat.RFC4180.format(
            "transactionId", "httpMethod", "url", "body", "requestDate", "httpStatus",
            "responseDate");

    /** API通信ログID */
    private Long seqApiLogId;
    /** トランザクションID */
    private String transactionId;
    /** HTTPメソッド */
    private String httpMethod;
    /** 記録対象のAPIリクエストのURL */
    private String url;
    /** リクエストBody */
    private String body;
    /** リクエスト送信日時 */
    private String requestDate;
    /** HTTPステータス */
    private String httpStatus;
    /** レスポンス受信日時 */
    private String responseDate;

    /**
     * API通信ログIDを返す
     *
     * @return API通信ログID
     */
    public Long getSeqApiLogId() {
        return seqApiLogId;
    }

    /**
     * API通信ログIDを設定する
     *
     * @param seqApiLogId
     *     API通信ログID
     */
    public void setSeqApiLogId(Long seqApiLogId) {
        this.seqApiLogId = seqApiLogId;
    }

    /**
     * トランザクションIDを返す
     *
     * @return トランザクションID
     */
    public String getTransactionId() {
        return transactionId;
    }

    /**
     * トランザクションIDを設定する
     *
     * @param transactionId
     *     トランザクションID
     */
    public void setTransactionId(String transactionId) {
        this.transactionId = transactionId;
    }

    /**
     * HTTPメソッドを返す
     *
     * @return 記録対象のAPIリクエストのHTTPメソッド名
     */
    public String getHttpMethod() {
        return httpMethod;
    }

    /**
     * HTTPメソッドを設定する
     *
     * @param httpMethod
     *     HTTPメソッド
     */
    public void setHttpMethod(String httpMethod) {
        this.httpMethod = httpMethod;
    }

    /**
     * URLを返す
     *
     * @return ログに記録されたAPIリクエストの送信先URL
     */
    public String getUrl() {
        return url;
    }

    /**
     * URLを設定する
     *
     * @param url
     *     記録対象のAPIリクエストの送信先URL
     */
    public void setUrl(String url) {
        this.url = url;
    }

    /**
     * リクエストBodyを返す
     *
     * @return リクエストBody
     */
    public String getBody() {
        return body;
    }

    /**
     * リクエストBodyを設定する
     *
     * @param body
     *     リクエストBody
     */
    public void setBody(String body) {
        this.body = body;
    }

    /**
     * リクエスト送信日時を返す
     *
     * @return リクエスト送信日時
     */
    public String getRequestDate() {
        return requestDate;
    }

    /**
     * リクエスト送信日時を設定する
     *
     * @param requestDate
     *     リクエスト送信日時
     */
    public void setRequestDate(String requestDate) {
        this.requestDate = requestDate;
    }

    /**
     * HTTPステータスを返す
     *
     * @return API応答で受信したHTTPステータスコード
     */
    public String getHttpStatus() {
        return httpStatus;
    }

    /**
     * HTTPステータスを設定する
     *
     * @param httpStatus
     *     HTTPステータス
     */
    public void setHttpStatus(String httpStatus) {
        this.httpStatus = httpStatus;
    }

    /**
     * レスポンス受信日時を返す
     *
     * @return レスポンス受信日時
     */
    public String getResponseDate() {
        return responseDate;
    }

    /**
     * レスポンス受信日時を設定する
     *
     * @param responseDate
     *     レスポンス受信日時
     */
    public void setResponseDate(String responseDate) {
        this.responseDate = responseDate;
    }

    /**
     * バッチが改行を付加するため、レコード区切りを含めずに列順を固定して整形する。
     *
     * @return CSVの明細1件
     */
    public String toCsvLine() {
        return CSVFormat.RFC4180.format(
                transactionId, httpMethod, url, body, requestDate, httpStatus, responseDate);
    }
}
