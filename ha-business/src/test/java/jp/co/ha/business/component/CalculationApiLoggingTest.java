package jp.co.ha.business.component;

import static java.nio.charset.StandardCharsets.*;
import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.web.client.RestClient;

import com.sun.net.httpserver.HttpServer;

import jp.co.ha.business.api.node.BasicHealthInfoCalcApi;
import jp.co.ha.business.api.node.BreathingCapacityCalcApi;
import jp.co.ha.business.api.node.CalorieCalcApi;
import jp.co.ha.business.api.node.request.BasicHealthInfoCalcApiRequest;
import jp.co.ha.business.api.node.request.BreathingCapacityCalcApiRequest;
import jp.co.ha.business.api.node.request.CalorieCalcApiRequest;
import jp.co.ha.business.api.node.response.BaseNodeApiResponse;
import jp.co.ha.business.api.node.response.BaseNodeApiResponse.Result;
import jp.co.ha.business.type.GenderType;
import jp.co.ha.common.web.api.ApiConnectInfo;
import jp.co.ha.common.web.api.BaseApi;
import jp.co.ha.common.web.form.BaseApiRequest;
import jp.co.ha.common.web.form.BaseApiResponse;

/**
 * 計算APIの送信内容と、アプリケーションログ・通信ログに残る情報を照合する。
 *
 * @version 1.0.0
 */
@ExtendWith(OutputCaptureExtension.class)
public class CalculationApiLoggingTest {

    /**
     * 基礎健康情報の入力値と標準体重がログに残らないことを確認する。
     *
     * @param output
     *     クライアントのログ出力
     * @throws Exception
     *     テスト用サーバーの起動や通信ログの生成に失敗した場合
     */
    @Test
    void protectsBasicCalculation(CapturedOutput output) throws Exception {
        var request = new BasicHealthInfoCalcApiRequest();
        request.setHeight(new BigDecimal("171.56"));
        request.setWeight(new BigDecimal("63.27"));
        verifyLogs(new BasicHealthInfoCalcApi(RestClient.builder()), request, "/basic",
                Set.of("height=171.56", "weight=63.27"), """
                        {"result":0,"basic_health_info":{"bmi":21.497,"standard_weight":64.752}}
                        """, "64.752", output);
    }

    /**
     * 肺活量計算の入力値と予測肺活量がログに残らないことを確認する。
     *
     * @param output
     *     クライアントのログ出力
     * @throws Exception
     *     テスト用サーバーの起動や通信ログの生成に失敗した場合
     */
    @Test
    void protectsBreathingCapacityCalculation(CapturedOutput output) throws Exception {
        var request = new BreathingCapacityCalcApiRequest();
        request.setAge(42);
        request.setGenderType(GenderType.FEMALE);
        request.setHeight(new BigDecimal("171.56"));
        verifyLogs(new BreathingCapacityCalcApi(RestClient.builder()), request,
                "/breathing_capacity", Set.of("age=42", "gender=1", "height=171.56"), """
                        {"result":0,"breathing_capacity_calc_result":{"predict_breathing_capacity":3201.25}}
                        """, "3201.25", output);
    }

    /**
     * カロリー計算の入力値と基礎代謝量がログに残らないことを確認する。
     *
     * @param output
     *     クライアントのログ出力
     * @throws Exception
     *     テスト用サーバーの起動や通信ログの生成に失敗した場合
     */
    @Test
    void protectsCalorieCalculation(CapturedOutput output) throws Exception {
        var request = new CalorieCalcApiRequest();
        request.setAge(42);
        request.setGenderType(GenderType.FEMALE);
        request.setHeight(new BigDecimal("171.56"));
        request.setWeight(new BigDecimal("63.27"));
        request.setLifeWorkMetabolism(new BigDecimal("501.33"));
        verifyLogs(new CalorieCalcApi(RestClient.builder()), request, "/calorie",
                Set.of("age=42", "gender=1", "height=171.56", "weight=63.27",
                        "life_work_metabolism=501.33"), """
                        {"result":0,"calorie_calc_result":{"base_metabolism":1490.11}}
                        """, "1490.11", output);
    }

    /**
     * 正常時とHTTPエラー時に入力はGETで送信し、ログには通信概要だけを残すことを確認する。
     *
     * @param <Rq>
     *     計算要求の型
     * @param <Rs>
     *     計算応答の型
     * @param api
     *     計算クライアント
     * @param request
     *     送信する計算要求
     * @param path
     *     計算APIのパス
     * @param query
     *     送信するクエリ項目
     * @param successBody
     *     正常応答の本文
     * @param calculatedValue
     *     正常応答に含まれる計算値
     * @param output
     *     クライアントのログ出力
     * @throws Exception
     *     テスト用サーバーの起動や通信ログの生成に失敗した場合
     */
    private <Rq extends BaseApiRequest, Rs extends BaseNodeApiResponse & BaseApiResponse>
            void verifyLogs(BaseApi<Rq, Rs> api, Rq request, String path, Set<String> query,
                    String successBody, String calculatedValue, CapturedOutput output)
                    throws Exception {
        var logs = new ApiLogComponent(null, null, null, null);
        AtomicReference<String> received = new AtomicReference<>();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(path, exchange -> {
            try (exchange) {
                received.set(exchange.getRequestURI().getRawQuery());
                boolean fail = exchange.getRequestHeaders().containsKey("X-Test-Error");
                byte[] body = (fail ? """
                        {"result":1,"detail":"private-error-data"}
                        """ : successBody).getBytes(UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(fail ? 400 : 200, body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + path;
            for (boolean fail : new boolean[] { false, true }) {
                var info = new ApiConnectInfo().withUrlSupplier(() -> url);
                if (fail) {
                    info.addHeader("X-Test-Error", "private-header");
                }
                var response = api.callApi(request, info);
                assertEquals(fail ? Result.FAILURE : Result.SUCCESS, response.getResult());
                assertEquals(query, Set.of(received.getAndSet(null).split("&")));
                var event = logs.getPayload4NodeApi(api, info, request, response, "tx-23");
                assertEquals("tx-23", event.transactionId());
                assertEquals(api.getApiName(), event.apiName());
                assertEquals("GET", event.httpMethod());
                assertEquals(url, event.url());
                assertNull(event.body());
                if (fail) {
                    assertTrue(event.detail().contains("通信エラー"));
                } else {
                    assertEquals(200, event.httpStatus());
                    assertNull(event.detail());
                }
                String recorded = output.getAll() + event;
                assertTrue(output.getAll().contains(url));
                assertFalse(recorded.contains(url + "?"));
                assertFalse(recorded.contains("171.56"));
                assertFalse(recorded.contains("63.27"));
                assertFalse(recorded.contains("501.33"));
                assertFalse(recorded.contains(calculatedValue));
                assertFalse(recorded.contains("private-error-data"));
                assertFalse(recorded.contains("private-header"));
            }
        } finally {
            server.stop(0);
        }
    }
}
