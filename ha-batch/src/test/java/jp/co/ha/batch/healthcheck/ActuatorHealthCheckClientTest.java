package jp.co.ha.batch.healthcheck;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;

import com.sun.net.httpserver.HttpServer;

import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * HTTP ステータスと JSON の両方から Actuator の死活確認結果を判定することを検証する。
 *
 * @version 1.0.0
 */
public class ActuatorHealthCheckClientTest {

    /**
     * HTTP 200 と厳密な UP の組み合わせを成功とし、応答の HTTP ステータスを記録することを確認する。
     *
     * @param statusCode
     *     監視先の HTTP ステータス
     * @param body
     *     監視先の応答本文
     * @param expectedUp
     *     死活判定の期待値
     * @throws Exception
     *     テスト用の HTTP サーバーを起動できなかった場合
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "200 | {\"status\":\"UP\"} | true",
            "200 | {\"status\":\"DOWN\"} | false",
            "200 | {\"status\":\"UNKNOWN\"} | false",
            "200 | {\"status\":\"up\"} | false",
            "200 | {\"result\":\"0\"} | false",
            "200 | {\"status\":null} | false",
            "200 | {\"status\":1} | false",
            "200 | invalid-json | false",
            "201 | {\"status\":\"UP\"} | false",
            "302 | {\"status\":\"UP\"} | false",
            "503 | {\"status\":\"UP\"} | false"
    })
    void requiresHttp200AndUp(int statusCode, String body, boolean expectedUp) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/actuator/health/liveness", exchange -> {
            try (exchange) {
                byte[] response = body.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.getResponseHeaders().set("Location", "/redirect-target");
                exchange.sendResponseHeaders(statusCode, response.length);
                exchange.getResponseBody().write(response);
            }
        });
        server.start();
        try {
            String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/api/root/";
            var connection = new ApiConnectInfo()
                    .withUrlSupplier(() -> ActuatorHealthCheckClient.livenessUrl(baseUrl));
            var client = new ActuatorHealthCheckClient(RestClient.builder());

            assertEquals(expectedUp, client.isUp(connection));
            assertEquals(HttpStatus.valueOf(statusCode), connection.getHttpStatus());
            assertNotNull(connection.getRequestDate());
            assertNotNull(connection.getResponseDate());
        } finally {
            server.stop(0);
        }
    }
}
