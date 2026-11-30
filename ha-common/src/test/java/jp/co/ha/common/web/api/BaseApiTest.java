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

@Timeout(10)
class BaseApiTest {

    private static final TestRequest REQUEST = new TestRequest(LocalDate.of(2026, 1, 2));
    private static final String RESPONSE_JSON = """
            {"message":"ok","unknown":true}
            """;

    private final AtomicReference<ReceivedRequest> receivedRequest = new AtomicReference<>();
    private HttpServer server;

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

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
        ReceivedRequest received = receivedRequest.get();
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

    @ParameterizedTest
    @ValueSource(strings = { "POST", "PUT", "DELETE" })
    void sendsJsonBodyWithDateAsText(String method) throws IOException {
        ApiConnectInfo info = startServer(HttpStatus.OK, RESPONSE_JSON);

        TestResponse response = new TestApi(HttpMethod.valueOf(method)).callApi(REQUEST, info);

        assertEquals("ok", response.message);
        ReceivedRequest received = receivedRequest.get();
        assertEquals(method, received.method());
        assertEquals(MediaType.APPLICATION_JSON_VALUE,
                received.headers().getFirst(HttpHeaders.CONTENT_TYPE));
        assertEquals("{\"date\":\"2026-01-02\"}", received.body());
    }

    @ParameterizedTest
    @ValueSource(strings = { "POST", "PUT", "DELETE" })
    void supportsAbsentRequestAndResponseBodies(String method) throws IOException {
        ApiConnectInfo info = startServer(HttpStatus.NO_CONTENT, null);
        HttpMethod httpMethod = HttpMethod.valueOf(method);

        assertNull(new TestApi(httpMethod).callApi(null, info));

        assertEquals(HttpStatus.NO_CONTENT, info.getHttpStatus());
        assertNotNull(info.getResponseDate());
        ReceivedRequest received = receivedRequest.get();
        assertEquals(method, received.method());
        assertEquals("", received.body());
        String expectedContentType = HttpMethod.DELETE.equals(httpMethod)
                ? MediaType.APPLICATION_FORM_URLENCODED_VALUE
                : MediaType.APPLICATION_JSON_VALUE;
        assertEquals(expectedContentType, received.headers().getFirst(HttpHeaders.CONTENT_TYPE));
    }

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

    private ApiConnectInfo startServer(HttpStatus status, String responseBody) throws IOException {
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
        return new ApiConnectInfo().withUrlSupplier(() -> "http://127.0.0.1:" + port + "/api%20test");
    }

    private record ReceivedRequest(String method, URI uri, Headers headers, String body) {
    }

    public static class TestRequest implements BaseApiRequest {

        @JsonProperty("date")
        private LocalDate date;

        TestRequest(LocalDate date) {
            this.date = date;
        }

        public LocalDate getDate() {
            return date;
        }

        public void setDate(LocalDate date) {
            this.date = date;
        }
    }

    public static class TestResponse implements BaseApiResponse {

        @JsonProperty("message")
        private String message;

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }
    }

    private static class TestApi extends BaseApi<TestRequest, TestResponse> {

        private final HttpMethod method;

        TestApi(HttpMethod method) {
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
}
