package jp.co.ha.common.web.api;

import static java.nio.charset.StandardCharsets.*;
import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.http.converter.autoconfigure.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.boot.restclient.autoconfigure.RestClientAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.web.client.RestClient;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;

import jp.co.ha.common.exception.SystemRuntimeException;
import jp.co.ha.common.type.BaseEnum;
import jp.co.ha.common.web.form.BaseApiRequest;
import jp.co.ha.common.web.form.BaseApiResponse;

/**
 * ローカルHTTPサーバーを使って外部API呼び出しのリクエスト形式とレスポンス処理を検証する。
 *
 * @version 1.0.0
 */
@Timeout(10)
@SpringJUnitConfig(BaseApiTest.ClientConfiguration.class)
public class BaseApiTest {

    /** 日付のクエリ化と本文への変換を確認する共通リクエスト。 */
    private static final TestRequest testRequest = new TestRequest(LocalDate.of(2026, 1, 2));
    /** 未定義の項目を含むレスポンスでも必要な値を読み取ることを確認するJSON。 */
    private static final String RESPONSE_JSON = """
            {"message":"ok","unknown":true}
            """;

    /** HTTPハンドラーが受け取ったリクエストをテストスレッドから参照するための記録。 */
    private final AtomicReference<ReceivedRequest> receivedRequest = new AtomicReference<>();
    /** 実際の外部APIクライアントと同じ自動構成で用意するビルダー。 */
    private final RestClient.Builder restClientBuilder;
    /** テストごとに起動し、完了後に停止するローカルHTTPサーバー。 */
    private HttpServer server;

    /**
     * テストごとに自動構成されたビルダーを受け取る。
     *
     * @param restClientBuilder
     *     HTTPメッセージ変換と検証用ヘッダーが設定されたビルダー
     */
    @Autowired
    public BaseApiTest(RestClient.Builder restClientBuilder) {
        this.restClientBuilder = restClientBuilder;
    }

    /**
     * テストが起動したHTTPサーバーを停止し、使用したポートを解放する。
     */
    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    /**
     * GETのクエリと自動構成で追加したヘッダーを検証し、レスポンスの未定義フィールドが無視されることを確認する。
     *
     * @throws IOException
     *     テスト用HTTPサーバーの起動に失敗した場合
     */
    @Test
    void sendsGetWithQueryAndHeadersAndReadsJsonWithUnknownFields() throws IOException {
        ApiConnectInfo info = startServer(HttpStatus.OK, RESPONSE_JSON)
                .withCharset(StandardCharsets.UTF_16)
                .withHeader("X-Test", "custom-value");

        TestResponse response = new TestApi(restClientBuilder, HttpMethod.GET)
                .callApi(testRequest, info);

        assertEquals("ok", response.message);
        assertEquals(HttpStatus.OK, info.getHttpStatus());
        assertNotNull(info.getRequestDate());
        assertNotNull(info.getResponseDate());
        ReceivedRequest received = receivedRequest.get();
        assertEquals("GET", received.method());
        assertEquals("/api%20test", received.uri().getRawPath());
        assertEquals("date=2026-01-02", received.uri().getRawQuery());
        assertEquals(MediaType.APPLICATION_JSON_VALUE,
                received.headers().getFirst(HttpHeaders.ACCEPT));
        assertTrue("UTF-16".equalsIgnoreCase(
                received.headers().getFirst(HttpHeaders.ACCEPT_CHARSET)));
        assertEquals("custom-value", received.headers().getFirst("X-Test"));
        assertEquals("auto-configured", received.headers().getFirst("X-Test-Client"));
        assertNull(received.headers().getFirst(HttpHeaders.CONTENT_TYPE));
        assertEquals("", received.body());
    }

    /**
     * 通信概要のみを記録する場合もGETのクエリは送信し、ログ用URIからだけ除外する。
     *
     * @throws IOException
     *     テスト用HTTPサーバーの起動に失敗した場合
     */
    @Test
    void omitsSensitiveQueryOnlyFromLogUri() throws IOException {
        var info = startServer(HttpStatus.OK, RESPONSE_JSON);
        var api = new TestApi(restClientBuilder, HttpMethod.GET, false);

        assertEquals("ok", api.callApi(testRequest, info).message);

        URI sent = receivedRequest.get().uri();
        assertEquals("date=2026-01-02", sent.getRawQuery());
        URI logged = api.getLogUri(api.getUri(info, testRequest));
        assertEquals(info.getUrlSupplier().get(), logged.toString());
        assertEquals(logged, api.getLogUri(logged));
    }

    /**
     * GETで既存のクエリにDTOの値を追加し、日本語や記号を含む値を一つのパラメータとして送信する。
     *
     * @throws IOException
     *     テスト用HTTPサーバーの起動に失敗した場合
     */
    @Test
    void sendsEncodedGetParametersAlongsideExistingQuery() throws IOException {
        ApiConnectInfo info = startServer(HttpStatus.OK, RESPONSE_JSON);
        String baseUrl = info.getUrlSupplier().get();
        info.setUrlSupplier(() -> baseUrl + "?fixed=x%2By&fixed=z");
        QueryRequest request = new QueryRequest();
        request.setText("日本 語+&=#%2F/?{}");
        request.setEmpty("");
        request.setStatus(QueryStatus.ACTIVE);

        TestResponse response = new TestApi(restClientBuilder, HttpMethod.GET)
                .callApi(request, info);

        assertEquals("ok", response.message);
        URI receivedUri = receivedRequest.get().uri();
        assertEquals("/api%20test", receivedUri.getRawPath());
        assertEquals("fixed=x%2By&fixed=z&search_text=%E6%97%A5%E6%9C%AC%20%E8%AA%9E"
                + "%2B%26%3D%23%252F%2F%3F%7B%7D&empty=&status=a%2Bb",
                receivedUri.getRawQuery());
    }

    /**
     * GETのクエリ項目がすべてnullの場合は、接続先のURIをそのまま利用することを確認する。
     */
    @Test
    void keepsBaseUriWhenAllQueryValuesAreNull() {
        String baseUrl = "https://example.test/api%20test?fixed=1#section";
        ApiConnectInfo info = new ApiConnectInfo();
        info.setUrlSupplier(() -> baseUrl);

        URI uri = new TestApi(restClientBuilder, HttpMethod.GET).getUri(info,
                new QueryRequest());

        assertEquals(baseUrl, uri.toString());
    }

    /**
     * GETで追加するクエリが、接続先URLのフラグメントより前に配置されることを確認する。
     */
    @Test
    void addsGetQueryBeforeFragment() {
        ApiConnectInfo info = new ApiConnectInfo();
        info.setUrlSupplier(() -> "https://example.test/api?fixed=1#section%20one");

        URI uri = new TestApi(restClientBuilder, HttpMethod.GET).getUri(info, testRequest);

        assertEquals("https://example.test/api?fixed=1&date=2026-01-02#section%20one",
                uri.toString());
    }

    /**
     * 不正な接続先URLがURI生成時にアプリケーションの例外として通知されることを確認する。
     */
    @Test
    void rejectsInvalidBaseUrl() {
        ApiConnectInfo info = new ApiConnectInfo();
        info.setUrlSupplier(() -> "https://example.test/api%zz");
        TestApi api = new TestApi(restClientBuilder, HttpMethod.GET);

        assertThrows(SystemRuntimeException.class, () -> api.getUri(info, testRequest));
    }

    /**
     * 日付を含むリクエストがJSONで送信され、日付がISO形式の文字列になることを確認する。
     *
     * @param method
     *     検証するHTTPメソッド
     * @throws IOException
     *     テスト用HTTPサーバーの起動に失敗した場合
     */
    @ParameterizedTest
    @ValueSource(strings = { "POST", "PUT", "DELETE" })
    void sendsJsonBodyWithDateAsText(String method) throws IOException {
        ApiConnectInfo info = startServer(HttpStatus.OK, RESPONSE_JSON);

        TestResponse response = new TestApi(restClientBuilder, HttpMethod.valueOf(method))
                .callApi(testRequest, info);

        assertEquals("ok", response.message);
        ReceivedRequest received = receivedRequest.get();
        assertEquals(method, received.method());
        assertEquals(MediaType.APPLICATION_JSON_VALUE,
                received.headers().getFirst(HttpHeaders.CONTENT_TYPE));
        assertEquals("{\"date\":\"2026-01-02\"}", received.body());
    }

    /**
     * 本文のないリクエストと空のレスポンスを処理できることを確認する。
     *
     * @param method
     *     検証するHTTPメソッド
     * @throws IOException
     *     テスト用HTTPサーバーの起動に失敗した場合
     */
    @ParameterizedTest
    @ValueSource(strings = { "POST", "PUT", "DELETE" })
    void supportsAbsentRequestAndResponseBodies(String method) throws IOException {
        ApiConnectInfo info = startServer(HttpStatus.NO_CONTENT, null);
        HttpMethod httpMethod = HttpMethod.valueOf(method);

        assertNull(new TestApi(restClientBuilder, httpMethod).callApi(null, info));

        assertEquals(HttpStatus.NO_CONTENT, info.getHttpStatus());
        assertNotNull(info.getResponseDate());
        ReceivedRequest received = receivedRequest.get();
        assertEquals(method, received.method());
        assertEquals("", received.body());
        String expectedContentType = HttpMethod.DELETE.equals(httpMethod)
                ? MediaType.APPLICATION_FORM_URLENCODED_VALUE
                : MediaType.APPLICATION_JSON_VALUE;
        assertEquals(expectedContentType,
                received.headers().getFirst(HttpHeaders.CONTENT_TYPE));
    }

    /**
     * HTTPエラーでは通信エラーを応答に設定し、成功時の応答情報が設定されないことを確認する。
     *
     * @param errorStatus
     *     サーバーが返すエラーのHTTPステータス
     * @throws IOException
     *     テスト用HTTPサーバーの起動に失敗した場合
     */
    @ParameterizedTest
    @EnumSource(value = HttpStatus.class, names = { "BAD_REQUEST",
            "INTERNAL_SERVER_ERROR" })
    void bindsCommunicationErrorWithoutSuccessfulResponseMetadata(HttpStatus errorStatus)
            throws IOException {
        ApiConnectInfo info = startServer(errorStatus, RESPONSE_JSON);

        TestResponse response = new TestApi(restClientBuilder, HttpMethod.GET)
                .callApi(testRequest, info);

        assertEquals("通信エラーです.", response.message);
        assertNotNull(info.getRequestDate());
        assertNull(info.getHttpStatus());
        assertNull(info.getResponseDate());
    }

    /**
     * 指定したレスポンスを返すサーバーを空きポートで起動し、受信したリクエストを検証用に保存する。
     *
     * @param status
     *     サーバーが返すHTTPステータス
     * @param responseBody
     *     返すJSONの文字列。本文なしの場合は{@code null}
     * @return 起動したサーバーのURLを持つAPI接続情報
     * @throws IOException
     *     テスト用HTTPサーバーの起動に失敗した場合
     */
    private ApiConnectInfo startServer(HttpStatus status, String responseBody)
            throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            try (exchange) {
                receivedRequest.set(new ReceivedRequest(exchange.getRequestMethod(),
                        exchange.getRequestURI(), exchange.getRequestHeaders(),
                        new String(exchange.getRequestBody().readAllBytes(), UTF_8)));
                if (responseBody == null) {
                    exchange.sendResponseHeaders(status.value(), -1);
                } else {
                    byte[] body = responseBody.getBytes(UTF_8);
                    exchange.getResponseHeaders().set(HttpHeaders.CONTENT_TYPE,
                            MediaType.APPLICATION_JSON_VALUE);
                    exchange.sendResponseHeaders(status.value(), body.length);
                    exchange.getResponseBody().write(body);
                }
            }
        });
        server.start();
        int port = server.getAddress().getPort();
        return new ApiConnectInfo()
                .withUrlSupplier(() -> "http://127.0.0.1:" + port + "/api%20test");
    }

    /**
     * クライアントが送信した内容を確認するためのHTTPリクエストの記録。
     *
     * @param method
     *     受信したリクエストのHTTPメソッド
     * @param uri
     *     受信したリクエストのURI
     * @param headers
     *     受信したHTTPリクエストヘッダー
     * @param body
     *     UTF-8で読み取ったリクエスト本文
     * @version 1.0.0
     */
    public record ReceivedRequest(String method, URI uri, Headers headers, String body) {
    }

    /**
     * 日付のクエリ化とJSON変換を検証するリクエスト。
     *
     * @version 1.0.0
     */
    public static class TestRequest implements BaseApiRequest {

        /** HTTPメソッドに応じてクエリまたはJSON本文に出力する日付。 */
        @JsonProperty("date")
        private LocalDate date;

        /**
         * 指定した日付を使って送信テストのリクエストを生成する。
         *
         * @param date
         *     リクエストに含める日付
         */
        TestRequest(LocalDate date) {
            this.date = date;
        }

        /**
         * 送信対象の日付を取得する。
         *
         * @return 送信対象の日付
         */
        public LocalDate getDate() {
            return date;
        }

        /**
         * 送信する日付を設定する。
         *
         * @param date
         *     リクエストに含める日付
         */
        public void setDate(LocalDate date) {
            this.date = date;
        }
    }

    /**
     * クエリの項目名、エンコード、値の変換、および継承した項目の扱いを検証するリクエスト。
     *
     * @version 1.0.0
     */
    public static class QueryRequest extends TestRequest {

        /** Javaのプロパティ名と異なるクエリ名で送信する検索文字列。 */
        @JsonProperty("search_text")
        private String text;
        /** 値が空文字の場合にも送信される項目。 */
        @JsonProperty("empty")
        private String empty;
        /** コード値で送信されるステータス。 */
        @JsonProperty("status")
        private QueryStatus status;
        /** nullの場合に送信対象から外れる項目。 */
        @JsonProperty("optional")
        private String optional;

        /**
         * 継承した日付を設定し、クエリに含まれないことを検証できるようにする。
         */
        public QueryRequest() {
            super(LocalDate.of(2026, 1, 2));
        }

        /**
         * 検索文字列を取得する。
         *
         * @return 検索文字列
         */
        public String getText() {
            return text;
        }

        /**
         * エンコードを検証する文字列を設定する。
         *
         * @param text
         *     検索文字列
         */
        public void setText(String text) {
            this.text = text;
        }

        /**
         * 空文字を送信する項目の値を取得する。
         *
         * @return 空文字を送信する項目の値
         */
        public String getEmpty() {
            return empty;
        }

        /**
         * 空文字を送信する項目の値を設定する。
         *
         * @param empty
         *     空文字を送信する項目の値
         */
        public void setEmpty(String empty) {
            this.empty = empty;
        }

        /**
         * ステータスを取得する。
         *
         * @return ステータス
         */
        public QueryStatus getStatus() {
            return status;
        }

        /**
         * コード値に変換するステータスを設定する。
         *
         * @param status
         *     ステータス
         */
        public void setStatus(QueryStatus status) {
            this.status = status;
        }

        /**
         * 省略可能な項目の値を取得する。
         *
         * @return 省略可能な項目の値
         */
        public String getOptional() {
            return optional;
        }

        /**
         * 省略可能な項目の値を設定する。
         *
         * @param optional
         *     省略可能な項目の値
         */
        public void setOptional(String optional) {
            this.optional = optional;
        }
    }

    /**
     * 列挙子の名前と送信するコード値が異なるステータス。
     *
     * @version 1.0.0
     */
    public enum QueryStatus implements BaseEnum {

        /** 有効を表すステータス。 */
        ACTIVE;

        @Override
        public String getValue() {
            return "a+b";
        }
    }

    /**
     * レスポンスのJSON変換と通信エラーの格納に使用するモデル。
     *
     * @version 1.0.0
     */
    public static class TestResponse implements BaseApiResponse {

        /** 応答の本文または通信エラーを保持するメッセージ。 */
        @JsonProperty("message")
        private String message;

        /**
         * APIから取得したメッセージまたは通信エラーを取得する。
         *
         * @return 応答本文または通信エラーメッセージ
         */
        public String getMessage() {
            return message;
        }

        /**
         * JSONから読み取った値を応答メッセージとして保持する。
         *
         * @param message
         *     応答として保持するメッセージ
         */
        public void setMessage(String message) {
            this.message = message;
        }
    }

    /**
     * HTTPメソッドを切り替えて同じ外部APIクライアントを検証するテスト用実装。
     *
     * @version 1.0.0
     */
    public static class TestApi extends BaseApi<TestRequest, TestResponse> {

        /** 各テストケースで使用するHTTPメソッド。 */
        private final HttpMethod method;

        /**
         * 検証するHTTPメソッドを指定してクライアントを構築する。
         *
         * @param restClientBuilder
         *     自動構成されたHTTPクライアントのビルダー
         * @param method
         *     検証するHTTPメソッド
         */
        TestApi(RestClient.Builder restClientBuilder, HttpMethod method) {
            this(restClientBuilder, method, true);
        }

        /**
         * 通信ログへの入力値の出力有無を指定してクライアントを構築する。
         *
         * @param restClientBuilder
         *     HTTPメッセージ変換と検証用ヘッダーが設定されたビルダー
         * @param method
         *     検証するHTTPメソッド
         * @param logPayload
         *     入力値を記録する場合はtrue
         */
        TestApi(RestClient.Builder restClientBuilder, HttpMethod method, boolean logPayload) {
            super(restClientBuilder, logPayload);
            this.method = method;
        }

        @Override
        public TestResponse getResponse() {
            return new TestResponse();
        }

        @Override
        public HttpMethod getHttpMethod() {
            return method;
        }

        @Override
        public String getApiName() {
            return "Test API";
        }

        @Override
        public void bindErrorInfo(TestResponse response, String errorMessage) {
            response.message = errorMessage;
        }
    }

    /**
     * HTTPクライアントとJSON変換の自動構成を読み込むテスト設定。
     *
     * @version 1.0.0
     */
    @Configuration(proxyBeanMethods = false)
    @ImportAutoConfiguration({ JacksonAutoConfiguration.class,
            HttpMessageConvertersAutoConfiguration.class,
            RestClientAutoConfiguration.class })
    public static class ClientConfiguration {

        /**
         * 自動構成されたビルダーの設定が実際のHTTP要求に反映されるよう、検証用ヘッダーを追加する。
         *
         * @return 検証用ヘッダーを設定するカスタマイザー
         */
        @Bean
        RestClientCustomizer clientCustomizer() {
            return builder -> builder.defaultHeader("X-Test-Client", "auto-configured");
        }
    }
}
