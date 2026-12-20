package jp.co.ha.business.component;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.web.client.RestClient;

import jp.co.ha.business.api.node.BasicHealthInfoCalcApi;
import jp.co.ha.business.api.node.BreathingCapacityCalcApi;
import jp.co.ha.business.api.node.CalorieCalcApi;
import jp.co.ha.business.api.node.request.BasicHealthInfoCalcApiRequest;
import jp.co.ha.business.api.node.request.BreathingCapacityCalcApiRequest;
import jp.co.ha.business.api.node.request.CalorieCalcApiRequest;
import jp.co.ha.business.api.node.response.BaseNodeApiResponse.Result;
import jp.co.ha.business.api.node.response.BasicHealthInfoCalcApiResponse;
import jp.co.ha.business.api.node.response.BreathingCapacityCalcApiResponse;
import jp.co.ha.business.api.node.response.CalorieCalcApiResponse;
import jp.co.ha.business.breathingcapacity.dto.BreathingCapacityParam;
import jp.co.ha.business.breathingcapacity.dto.BreathingCapacityResult;
import jp.co.ha.business.breathingcapacity.service.impl.BreathingCapacityCalculationServiceImpl;
import jp.co.ha.business.calorie.dto.CalorieCalcParam;
import jp.co.ha.business.calorie.dto.CalorieCalcResult;
import jp.co.ha.business.calorie.service.impl.CalorieCalculationServiceImpl;
import jp.co.ha.business.dto.ApiLogQueuePayload;
import jp.co.ha.business.exception.BusinessErrorCode;
import jp.co.ha.business.io.file.properties.HealthInfoProperties;
import jp.co.ha.business.type.GenderType;
import jp.co.ha.common.exception.ApiException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 計算APIの接続先、応答から業務結果への変換、通信失敗時のログを検証する。
 *
 * @version 1.0.0
 */
public class CalculationApiComponentsTest {

    /**
     * 基礎健康情報計算の上流エラーがログに記録され、業務用の失敗コードに変換されることを検証する。
     *
     * @throws BaseException
     *     検証対象の通信ログにアクセスできなかった場合
     */
    @Test
    void logsBasicCalculationFailureBeforeRethrowing() throws BaseException {
        var api = mock(BasicHealthInfoCalcApi.class);
        var logs = mock(ApiLogComponent.class);
        var component = new BasicHealthInfoCalcApiComponent(logs, api, properties());
        var input = new BasicHealthInfoCalcApiRequest();
        var reply = new BasicHealthInfoCalcApiResponse();
        reply.setResult(Result.FAILURE);
        reply.setDetail("upstream unavailable");
        var payload = mock(ApiLogQueuePayload.class);
        when(api.callApi(same(input), any(ApiConnectInfo.class))).thenReturn(reply);
        when(logs.getPayload4NodeApi(same(api), any(ApiConnectInfo.class), same(input),
                same(reply), eq("tx-21")))
                        .thenReturn(payload);

        ApiException error = assertThrows(ApiException.class,
                () -> component.callBasicHealthInfoCalcApi(input, "tx-21"));

        assertEquals(BusinessErrorCode.BASIC_API_CONNECT_ERROR, error.getErrorCode());
        assertEquals("upstream unavailable", error.getDetail());
        verify(logs).registQueue(payload);
        var connection = ArgumentCaptor.forClass(ApiConnectInfo.class);
        verify(api).callApi(same(input), connection.capture());
        assertEquals("https://node.example.test/basic",
                connection.getValue().getUrlSupplier().get());
    }

    /**
     * 肺活量計算が年齢・性別・身長を外部APIに送り、計算値を入力情報と組み合わせることを検証する。
     *
     * @throws BaseException
     *     肺活量計算APIとの処理に失敗した場合
     */
    @Test
    void mapsBreathingCapacityInputAndResult() throws BaseException {
        var api = mock(BreathingCapacityCalcApi.class);
        var component = new BreathingCapacityCalculationServiceImpl(mock(ApiLogComponent.class),
                api, properties());
        var reply = new BreathingCapacityCalcApiResponse();
        reply.setResult(Result.SUCCESS);
        var value = new BreathingCapacityCalcApiResponse.BreathingCapacityCalcResult();
        value.setPredictBreathingCapacity(new BigDecimal("3201.25"));
        value.setBreathingCapacityPercentage(new BigDecimal("87.2"));
        reply.setBreathingCapacityCalcResult(value);
        when(api.callApi(any(), any())).thenReturn(reply);
        var input = new BreathingCapacityParam(42, GenderType.FEMALE,
                new BigDecimal("171.5"));

        BreathingCapacityResult result = component.calc(input);

        assertEquals(new BreathingCapacityResult(42, GenderType.FEMALE,
                new BigDecimal("171.5"),
                new BigDecimal("3201.25"), new BigDecimal("87.2")), result);
        var request = ArgumentCaptor.forClass(BreathingCapacityCalcApiRequest.class);
        var connection = ArgumentCaptor.forClass(ApiConnectInfo.class);
        verify(api).callApi(request.capture(), connection.capture());
        assertEquals(42, request.getValue().getAge());
        assertEquals(GenderType.FEMALE, request.getValue().getGenderType());
        assertEquals(new BigDecimal("171.5"), request.getValue().getHeight());
        assertEquals("https://node.example.test/breathing_capacity",
                connection.getValue().getUrlSupplier().get());
    }

    /**
     * カロリー計算の各入力がAPIに渡され、業務結果に入力値と計算値が保持されることを検証する。
     *
     * @param height
     *     入力した身長（cm）
     * @param weight
     *     入力した体重（kg）
     * @throws BaseException
     *     カロリー計算APIとの処理に失敗した場合
     */
    @ParameterizedTest
    @CsvSource({ "177,68", "165,55", "177,75", "180,68", "171.5,63.2" })
    void mapsCalorieInputAndResult(BigDecimal height, BigDecimal weight) throws BaseException {
        var api = mock(CalorieCalcApi.class);
        var component = new CalorieCalculationServiceImpl(mock(ApiLogComponent.class), api,
                properties());
        var reply = new CalorieCalcApiResponse();
        reply.setResult(Result.SUCCESS);
        var value = new CalorieCalcApiResponse.CalorieCalcResult();
        value.setBaseMetabolism(new BigDecimal("1490.11"));
        value.setLostCaloriePerDay(new BigDecimal("2020.24"));
        reply.setCalorieCalcResult(value);
        when(api.callApi(any(), any())).thenReturn(reply);
        var input = new CalorieCalcParam(42, GenderType.FEMALE, height, weight,
                new BigDecimal("1.7"));

        CalorieCalcResult result = component.calc(input);

        assertEquals(new CalorieCalcResult(42, GenderType.FEMALE, height, weight,
                new BigDecimal("1.7"), new BigDecimal("1490.11"), new BigDecimal("2020.24")),
                result);
        var request = ArgumentCaptor.forClass(CalorieCalcApiRequest.class);
        var connection = ArgumentCaptor.forClass(ApiConnectInfo.class);
        verify(api).callApi(request.capture(), connection.capture());
        assertEquals(42, request.getValue().getAge());
        assertEquals(GenderType.FEMALE, request.getValue().getGenderType());
        assertEquals(height, request.getValue().getHeight());
        assertEquals(weight, request.getValue().getWeight());
        assertEquals(new BigDecimal("1.7"), request.getValue().getLifeWorkMetabolism());
        assertEquals("https://node.example.test/calorie",
                connection.getValue().getUrlSupplier().get());

        var client = new CalorieCalcApi(RestClient.builder());
        var uri = client.getUri(connection.getValue(), request.getValue());
        assertEquals(Set.of("age=42", "gender=1", "height=" + height, "weight=" + weight,
                "life_work_metabolism=1.7"), Set.of(uri.getRawQuery().split("&")));

        var logs = new ApiLogComponent(null, null, null, null);
        var event = logs.getPayload4NodeApi(client, connection.getValue(), request.getValue(),
                reply, "tx-21");
        assertEquals("https://node.example.test/calorie", event.url());
        assertNull(event.body());
    }

    /**
     * カロリー計算APIの異常応答が通信ログに記録され、専用の例外に変換されることを検証する。
     *
     * @throws BaseException
     *     通信ログの検証に失敗した場合
     */
    @Test
    void logsCalorieCalculationFailureBeforeRethrowing() throws BaseException {
        var api = mock(CalorieCalcApi.class);
        var logs = mock(ApiLogComponent.class);
        var service = new CalorieCalculationServiceImpl(logs, api, properties());
        var input = new CalorieCalcParam(30, GenderType.MALE, new BigDecimal("177"),
                BigDecimal.ZERO, new BigDecimal("500"));
        var reply = new CalorieCalcApiResponse();
        reply.setResult(Result.FAILURE);
        reply.setDetail("Invalid parameters. weight is positive.");
        var payload = mock(ApiLogQueuePayload.class);
        when(api.callApi(any(), any())).thenReturn(reply);
        when(logs.transactionId()).thenReturn("tx-22");
        when(logs.getPayload4NodeApi(same(api), any(), any(), same(reply), eq("tx-22")))
                .thenReturn(payload);

        ApiException error = assertThrows(ApiException.class, () -> service.calc(input));

        assertEquals(BusinessErrorCode.CALORIE_API_CONNECT_ERROR, error.getErrorCode());
        assertEquals(reply.getDetail(), error.getDetail());
        verify(logs).registQueue(payload);
    }

    /**
     * 計算 API の呼び出しで使用する接続先設定を返す。
     *
     * @return テスト用の接続先設定
     */
    private HealthInfoProperties properties() {
        return new HealthInfoProperties("test-output", "https://node.example.test/",
                "https://dashboard.example.test/", "https://api.example.test/",
                "https://root.example.test/", "https://track.example.test/", false);
    }
}
