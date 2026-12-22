package jp.co.ha.common.web.api;

import java.nio.charset.Charset;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

import org.springframework.http.HttpStatus;

import jp.co.ha.common.log.annotation.Ignore;
import jp.co.ha.common.log.annotation.Mask;

/**
 * API接続情報のBeanクラス<br>
 * API設定情報は以下とする
 * <ul>
 * <li>文字コード(デフォルトでUTF-8)</li>
 * <li>リクエストヘッダーのMap</li>
 * <li>クエリパラメータのMap</li>
 * </ul>
 *
 * @version 1.0.0
 */
public class ApiConnectInfo {

    /** 健康管理API リクエストヘッダー:API-KEY */
    @Ignore
    public static final String X_API_KEY = "Api-Key";

    /** APIの接続先URLを呼び出し時に取得する処理。 */
    private Supplier<String> urlSupplier;
    /** HTTPリクエストのAccept-Charsetで通知する文字コード。既定値はUTF-8。 */
    private Charset charset = Charset.forName("UTF-8");
    /** 認証情報を含むリクエストヘッダMap */
    @Mask
    private Map<String, String> headerMap = new HashMap<>();
    /** HTTPステータス */
    private HttpStatus httpStatus;
    /** リクエスト送信日時 */
    private LocalDateTime requestDate;
    /** レスポンス受信日時 */
    private LocalDateTime responseDate;

    /**
     * URLSupplierを返す
     *
     * @return 接続先のURLを呼び出し時に決定する処理
     */
    public Supplier<String> getUrlSupplier() {
        return urlSupplier;
    }

    /**
     * URLSupplierを設定する
     *
     * @param urlSupplier
     *     接続時にAPIのURLを取得する処理
     */
    public void setUrlSupplier(Supplier<String> urlSupplier) {
        this.urlSupplier = urlSupplier;
    }

    /**
     * URLSupplierを設定する
     *
     * @param urlSupplier
     *     接続時にAPIのURLを取得する処理
     * @return 指定された設定を反映した、この接続情報
     */
    public ApiConnectInfo withUrlSupplier(Supplier<String> urlSupplier) {
        this.urlSupplier = urlSupplier;
        return this;
    }

    /**
     * 文字コードを返す
     *
     * @return HTTPで受け入れる文字コード
     */
    public Charset getCharset() {
        return charset;
    }

    /**
     * 文字コードを設定する
     *
     * @param charset
     *     文字コード
     */
    public void setCharset(Charset charset) {
        this.charset = charset;
    }

    /**
     * 文字コードを設定する
     *
     * @param charset
     *     文字コード
     */
    public void setCharset(String charset) {
        this.charset = Charset.forName(charset);
    }

    /**
     * 文字コードを設定する
     *
     * @param charset
     *     文字コード
     * @return 指定された設定を反映した、この接続情報
     */
    public ApiConnectInfo withCharset(Charset charset) {
        this.charset = charset;
        return this;
    }

    /**
     * リクエストヘッダMapを返す
     *
     * @return API呼び出し時に送信するHTTPヘッダーのマップ
     */
    public Map<String, String> getHeaderMap() {
        return headerMap;
    }

    /**
     * ヘッダーを追加する
     *
     * @param key
     *     パラメータキー
     * @param value
     *     パラメータ値
     */
    public void addHeader(String key, String value) {
        this.headerMap.put(key, value);
    }

    /**
     * ヘッダーを追加する
     *
     * @param key
     *     パラメータキー
     * @param value
     *     パラメータ値
     * @return 指定された設定を反映した、この接続情報
     */
    public ApiConnectInfo withHeader(String key, String value) {
        this.headerMap.put(key, value);
        return this;
    }

    /**
     * HTTPステータスを返す
     *
     * @return レスポンスのHTTPステータス
     */
    public HttpStatus getHttpStatus() {
        return httpStatus;
    }

    /**
     * HTTPステータスを設定する
     *
     * @param httpStatus
     *     HTTPステータス
     */
    public void setHttpStatus(HttpStatus httpStatus) {
        this.httpStatus = httpStatus;
    }

    /**
     * リクエスト送信日時を返す
     *
     * @return リクエスト送信日時
     */
    public LocalDateTime getRequestDate() {
        return requestDate;
    }

    /**
     * リクエスト送信日時を設定する
     *
     * @param requestDate
     *     リクエスト送信日時
     */
    public void setRequestDate(LocalDateTime requestDate) {
        this.requestDate = requestDate;
    }

    /**
     * レスポンス受信日時を返す
     *
     * @return レスポンス受信日時
     */
    public LocalDateTime getResponseDate() {
        return responseDate;
    }

    /**
     * レスポンス受信日時を設定する
     *
     * @param responseDate
     *     レスポンス受信日時
     */
    public void setResponseDate(LocalDateTime responseDate) {
        this.responseDate = responseDate;
    }

}
