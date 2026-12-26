package jp.co.ha.db.entity;

import java.io.Serializable;
import java.time.LocalDateTime;

import jp.co.ha.common.db.annotation.Entity;
import jp.co.ha.common.log.annotation.Ignore;

/**
 * API通信ログの一行を表す。
 *
 * @version 1.0.0
 */
@Entity
public class ApiLog implements Serializable {

    /** 直列化形式の互換性を判定する識別子。 */
    @Ignore
    private static final long serialVersionUID = 1L;
    /** API通信ログID。 */
    private Long seqApiLogId;
    /** トランザクションID。 */
    private String transactionId;
    /** API名。 */
    private String apiName;
    /** HTTPメソッド。 */
    private String httpMethod;
    /** リクエスト先のURL。 */
    private String url;
    /** リクエストBody。 */
    private String body;
    /** HTTPステータス。 */
    private Integer httpStatus;
    /** エラー詳細。 */
    private String detail;
    /** リクエスト送信日時。 */
    private LocalDateTime requestDate;
    /** レスポンス受信日時。 */
    private LocalDateTime responseDate;
    /** 削除フラグ。 */
    private Boolean deleteFlag;
    /** 登録日時。 */
    private LocalDateTime regDate;
    /** 更新日時。 */
    private LocalDateTime updateDate;

    /**
     * API通信ログIDを返す。
     *
     * @return API通信ログID
     */
    public Long getSeqApiLogId() {
        return seqApiLogId;
    }

    /**
     * API通信ログIDを設定する。
     *
     * @param seqApiLogId
     *     API通信ログID
     */
    public void setSeqApiLogId(Long seqApiLogId) {
        this.seqApiLogId = seqApiLogId;
    }

    /**
     * トランザクションIDを返す。
     *
     * @return トランザクションID
     */
    public String getTransactionId() {
        return transactionId;
    }

    /**
     * トランザクションIDを設定する。
     *
     * @param transactionId
     *     トランザクションID
     */
    public void setTransactionId(String transactionId) {
        this.transactionId = transactionId;
    }

    /**
     * API名を返す。
     *
     * @return API名
     */
    public String getApiName() {
        return apiName;
    }

    /**
     * API名を設定する。
     *
     * @param apiName
     *     API名
     */
    public void setApiName(String apiName) {
        this.apiName = apiName;
    }

    /**
     * HTTPメソッドを返す。
     *
     * @return HTTPメソッド
     */
    public String getHttpMethod() {
        return httpMethod;
    }

    /**
     * HTTPメソッドを設定する。
     *
     * @param httpMethod
     *     HTTPメソッド
     */
    public void setHttpMethod(String httpMethod) {
        this.httpMethod = httpMethod;
    }

    /**
     * URLを返す。
     *
     * @return URL
     */
    public String getUrl() {
        return url;
    }

    /**
     * URLを設定する。
     *
     * @param url
     *     URL
     */
    public void setUrl(String url) {
        this.url = url;
    }

    /**
     * リクエストBodyを返す。
     *
     * @return リクエストBody
     */
    public String getBody() {
        return body;
    }

    /**
     * リクエストBodyを設定する。
     *
     * @param body
     *     リクエストBody
     */
    public void setBody(String body) {
        this.body = body;
    }

    /**
     * HTTPステータスを返す。
     *
     * @return HTTPステータス
     */
    public Integer getHttpStatus() {
        return httpStatus;
    }

    /**
     * HTTPステータスを設定する。
     *
     * @param httpStatus
     *     HTTPステータス
     */
    public void setHttpStatus(Integer httpStatus) {
        this.httpStatus = httpStatus;
    }

    /**
     * エラー詳細を返す。
     *
     * @return エラー詳細
     */
    public String getDetail() {
        return detail;
    }

    /**
     * エラー詳細を設定する。
     *
     * @param detail
     *     エラー詳細
     */
    public void setDetail(String detail) {
        this.detail = detail;
    }

    /**
     * リクエスト送信日時を返す。
     *
     * @return リクエスト送信日時
     */
    public LocalDateTime getRequestDate() {
        return requestDate;
    }

    /**
     * リクエスト送信日時を設定する。
     *
     * @param requestDate
     *     リクエスト送信日時
     */
    public void setRequestDate(LocalDateTime requestDate) {
        this.requestDate = requestDate;
    }

    /**
     * レスポンス受信日時を返す。
     *
     * @return レスポンス受信日時
     */
    public LocalDateTime getResponseDate() {
        return responseDate;
    }

    /**
     * レスポンス受信日時を設定する。
     *
     * @param responseDate
     *     レスポンス受信日時
     */
    public void setResponseDate(LocalDateTime responseDate) {
        this.responseDate = responseDate;
    }

    /**
     * 削除フラグを返す。
     *
     * @return 削除フラグ
     */
    public Boolean getDeleteFlag() {
        return deleteFlag;
    }

    /**
     * 削除フラグを設定する。
     *
     * @param deleteFlag
     *     削除フラグ
     */
    public void setDeleteFlag(Boolean deleteFlag) {
        this.deleteFlag = deleteFlag;
    }

    /**
     * 登録日時を返す。
     *
     * @return 登録日時
     */
    public LocalDateTime getRegDate() {
        return regDate;
    }

    /**
     * 登録日時を設定する。
     *
     * @param regDate
     *     登録日時
     */
    public void setRegDate(LocalDateTime regDate) {
        this.regDate = regDate;
    }

    /**
     * 更新日時を返す。
     *
     * @return 更新日時
     */
    public LocalDateTime getUpdateDate() {
        return updateDate;
    }

    /**
     * 更新日時を設定する。
     *
     * @param updateDate
     *     更新日時
     */
    public void setUpdateDate(LocalDateTime updateDate) {
        this.updateDate = updateDate;
    }

}
