package jp.co.ha.common.web.api;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;

import jp.co.ha.common.web.form.BaseApiRequest;
import jp.co.ha.common.web.form.BaseApiResponse;

/**
 * ローカルHTTPサーバーを使って外部API呼び出しのリクエスト形式とレスポンス処理を検証する。
 *
 * @version 1.0.0
 */
@Timeout(10)
public class BaseApiTest {

    /** 日付のクエリ化と本文への変換を確認する共通リクエスト。 */
    private static final TestRequest REQUEST = new TestRequest(LocalDate.of(2026, 1, 2));
    /** 未定義の項目を含むレスポンスでも必要な値を読み取ることを確認するJSON。 */
    private static final String RESPONSE_JSON = """
            {"message":"ok","unknown":true}
            """;

    /** HTTPハンドラーが受け取ったリクエストをテストスレッドから参照するための記録。 */
    private final AtomicReference<ReceivedRequest> RECEIVED_REQUEST = new AtomicReference<>();
    /** テストごとに起動し、完了後に停止するローカルHTTPサーバー。 */
    private HttpServer server;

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
     * GETのクエリとヘッダーを検証し、レスポンスの未定義フィールドが無視されることを確認する。
     *
     * @throws IOException
     *     テスト用HTTPサーバーの起動に失敗した場合
     */
    @Test
    void sendsGetWithQueryAndHeadersAndReadsJsonWithUnknownFields() throws IOException {
        ApiConnectInfo info = startServer(HttpStatus.OK, RESPONSE_JSON)
                .withCharset(StandardCharsets.UTF_16)
                .withHeader("X-Test", "custom-value");

        TestResponse response = new TestApi(HttpMethod.GET).callApi(REQUEST, info);

        assertEquals("ok", response.message);
        assertEquals(HttpStatus.OK, info.getHttpStatus());
        assertNotNull(info.getRequestDate());
        assertNotNull(info.getResponseDate());
        ReceivedRequest received = RECEIVED_REQUEST.get();
        assertEquals("GET", received.method());
        assertEquals("/api%20test", received.uri().getRawPath());
        assertEquals("date=2026-01-02", received.uri().getRawQuery());
        assertEquals(MediaType.APPLICATION_JSON_VALUE,
                received.headers().getFirst(HttpHeaders.ACCEPT));
        assertTrue("UTF-16".equalsIgnoreCase(
                received.headers().getFirst(HttpHeaders.ACCEPT_CHARSET)));
        assertEquals("custom-value", received.headers().getFirst("X-Test"));
        assertNull(received.headers().getFirst(HttpHeaders.CONTENT_TYPE));
        assertEquals("", received.body());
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

        TestResponse response = new TestApi(HttpMethod.valueOf(method)).callApi(REQUEST, info);

        assertEquals("ok", response.message);
        ReceivedRequest received = RECEIVED_REQUEST.get();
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

        assertNull(new TestApi(httpMethod).callApi(null, info));

        assertEquals(HttpStatus.NO_CONTENT, info.getHttpStatus());
        assertNotNull(info.getResponseDate());
        ReceivedRequest received = RECEIVED_REQUEST.get();
        assertEquals(method, received.method());
        assertEquals("", received.body());
        String expectedContentType = HttpMethod.DELETE.equals(httpMethod)
                ? MediaType.APPLICATION_FORM_URLENCODED_VALUE
                : MediaType.APPLICATION_JSON_VALUE;
        assertEquals(expectedContentType, received.headers().getFirst(HttpHeaders.CONTENT_TYPE));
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
    @EnumSource(value = HttpStatus.class, names = { "BAD_REQUEST", "INTERNAL_SERVER_ERROR" })
    void bindsCommunicationErrorWithoutSuccessfulResponseMetadata(HttpStatus errorStatus)
            throws IOException {
        ApiConnectInfo info = startServer(errorStatus, RESPONSE_JSON);

        TestResponse response = new TestApi(HttpMethod.GET).callApi(REQUEST, info);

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
    private ApiConnectInfo startServer(HttpStatus status, String responseBody) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            try (exchange) {
                RECEIVED_REQUEST.set(new ReceivedRequest(exchange.getRequestMethod(),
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
        return new ApiConnectInfo().withUrlSupplier(() -> "http://127.0.0.1:" + port + "/api%20test");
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
    private record ReceivedRequest(String method, URI uri, Headers headers, String body) {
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
        private final HttpMethod METHOD;

        /**
         * 検証するHTTPメソッドを指定してクライアントを構築する。
         *
         * @param method
         *     検証するHTTPメソッド
         */
        TestApi(HttpMethod method) {
            this.METHOD = method;
        }

        @Override
        public TestResponse getResponse() {
            return new TestResponse();
        }

        @Override
        public HttpMethod getHttpMethod() {
            return METHOD;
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
}
