package jp.co.ha.business.api.track;

import static java.nio.charset.StandardCharsets.*;
import static org.junit.jupiter.api.Assertions.*;

import java.net.InetSocketAddress;
import java.util.HexFormat;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.web.client.RestClient;

import com.sun.net.httpserver.HttpServer;

import jp.co.ha.business.api.track.request.HealthInfoMigrateApiRequest;
import jp.co.ha.business.api.track.response.BaseTrackApiResponse.TrackApiResult;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * ループバックで連携要求の署名とログへの機密情報混入を検証する。
 *
 * @version 1.0.0
 */
@ExtendWith(OutputCaptureExtension.class)
public class HealthInfoMigrateApiTest {

    /**
     * 実際の送信本文から認証コードを照合し、鍵未設定時は送信しないことを確認する。
     *
     * @param output
     *     クライアントのログ出力
     * @throws Exception
     *     テスト用サーバーの起動や照合に失敗した場合
     */
    @Test
    void signsOnlyWithConfiguredKey(CapturedOutput output) throws Exception {
        String key = UUID.randomUUID().toString();
        var calls = new AtomicInteger();
        AtomicReference<String> signature = new AtomicReference<>();
        AtomicReference<String> timestamp = new AtomicReference<>();
        AtomicReference<byte[]> body = new AtomicReference<>();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/healthinfo/", exchange -> {
            try (exchange) {
                calls.incrementAndGet();
                signature.set(exchange.getRequestHeaders().getFirst("Authorization"));
                timestamp.set(exchange.getRequestHeaders().getFirst("X-Track-Timestamp"));
                body.set(exchange.getRequestBody().readAllBytes());
                byte[] result = """
                        {"result":0,"synced_at":"2026/01/01 00:00:00"}
                        """.getBytes(UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, result.length);
                exchange.getResponseBody().write(result);
            }
        });
        server.start();
        try {
            var info = new ApiConnectInfo().withUrlSupplier(() ->
                    "http://127.0.0.1:" + server.getAddress().getPort() + "/api/healthinfo/");
            var request = new HealthInfoMigrateApiRequest();
            request.setSeqUserId(987654321L);
            var api = new HealthInfoMigrateApi(RestClient.builder(), key);
            var result = api.callApi(request, info);
            assertEquals(TrackApiResult.SUCCESS, result.getResult());
            assertNotNull(result.getSyncedAt());
            assertTrue(timestamp.get().matches("[0-9]{10}"));
            var mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key.getBytes(UTF_8), mac.getAlgorithm()));
            mac.update(("POST\n/api/healthinfo/\n" + timestamp.get() + "\n").getBytes(UTF_8));
            assertEquals("Track-HMAC " + HexFormat.of().formatHex(mac.doFinal(body.get())),
                    signature.get());
            var unconfigured = new HealthInfoMigrateApi(RestClient.builder(), "");
            assertEquals(TrackApiResult.FAILURE, unconfigured.callApi(request, info).getResult());
            assertEquals(1, calls.get());
            assertFalse(output.getAll().contains("987654321"));
            assertFalse(output.getAll().contains(key));
            assertFalse(output.getAll().contains(signature.get()));
        } finally {
            server.stop(0);
        }
    }
}
