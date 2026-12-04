package jp.co.ha.business.component;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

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
import jp.co.ha.business.dto.ApiLogQueuePayload;
import jp.co.ha.business.dto.BreathingCapacityParam;
import jp.co.ha.business.dto.BreathingCapacityResult;
import jp.co.ha.business.dto.CalorieCalcParam;
import jp.co.ha.business.dto.CalorieCalcResult;
import jp.co.ha.business.exception.BusinessErrorCode;
import jp.co.ha.business.healthInfo.type.GenderType;
import jp.co.ha.business.io.file.properties.HealthInfoProperties;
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
        var component = new BasicHealthInfoCalcApiComponent();
        configure(component, api, logs);
        var input = new BasicHealthInfoCalcApiRequest();
        var reply = new BasicHealthInfoCalcApiResponse();
        reply.setResult(Result.FAILURE);
        reply.setDetail("upstream unavailable");
        var payload = mock(ApiLogQueuePayload.class);
        when(api.callApi(same(input), any(ApiConnectInfo.class))).thenReturn(reply);
        when(logs.getPayload4NodeApi(same(api), any(ApiConnectInfo.class), same(input), same(reply), eq("tx-21")))
                .thenReturn(payload);

        ApiException error = assertThrows(ApiException.class,
                () -> component.callBasicHealthInfoCalcApi(input, "tx-21"));

        assertEquals(BusinessErrorCode.BASIC_API_CONNECT_ERROR, error.getErrorCode());
        assertEquals("upstream unavailable", error.getDetail());
        verify(logs).registQueue(payload);
        var connection = ArgumentCaptor.forClass(ApiConnectInfo.class);
        verify(api).callApi(same(input), connection.capture());
        assertEquals("https://node.example.test/basic", connection.getValue().getUrlSupplier().get());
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
        var component = new BreathingCapacityApiComponent();
        configure(component, api, mock(ApiLogComponent.class));
        var reply = new BreathingCapacityCalcApiResponse();
        reply.setResult(Result.SUCCESS);
        var value = new BreathingCapacityCalcApiResponse.BreathingCapacityCalcResult();
        value.setPredictBreathingCapacity(new BigDecimal("3201.25"));
        value.setBreathingCapacityPercentage(new BigDecimal("87.2"));
        reply.setBreathingCapacityCalcResult(value);
        when(api.callApi(any(), any())).thenReturn(reply);
        var input = new BreathingCapacityParam(42, GenderType.FEMALE, new BigDecimal("171.5"));

        BreathingCapacityResult result = component.calc(input);

        assertEquals(new BreathingCapacityResult(42, GenderType.FEMALE, new BigDecimal("171.5"),
                new BigDecimal("3201.25"), new BigDecimal("87.2")), result);
        var request = ArgumentCaptor.forClass(BreathingCapacityCalcApiRequest.class);
        var connection = ArgumentCaptor.forClass(ApiConnectInfo.class);
        verify(api).callApi(request.capture(), connection.capture());
        assertEquals(42, request.getValue().getAge());
        assertEquals(GenderType.FEMALE, request.getValue().getGenderType());
        assertEquals(new BigDecimal("171.5"), request.getValue().getHeight());
        assertEquals("https://node.example.test/breathing_capacity", connection.getValue().getUrlSupplier().get());
    }

    /**
     * カロリー計算の業務結果がユーザの入力と外部の計算値を保持することを検証する。
     *
     * @throws BaseException
     *     カロリー計算APIとの処理に失敗した場合
     */
    @Test
    void retainsCalorieInputAndCalculationInResult() throws BaseException {
        var api = mock(CalorieCalcApi.class);
        var component = new CalorieApiComponent();
        configure(component, api, mock(ApiLogComponent.class));
        var reply = new CalorieCalcApiResponse();
        reply.setResult(Result.SUCCESS);
        var value = new CalorieCalcApiResponse.CalorieCalcResult();
        value.setBaseMetabolism(new BigDecimal("1490.11"));
        value.setLostCaloriePerDay(new BigDecimal("2020.24"));
        reply.setCalorieCalcResult(value);
        when(api.callApi(any(), any())).thenReturn(reply);
        var input = new CalorieCalcParam(42, GenderType.FEMALE, new BigDecimal("171.5"),
                new BigDecimal("63.2"), new BigDecimal("1.7"));

        CalorieCalcResult result = component.calc(input);

        assertEquals(new CalorieCalcResult(42, GenderType.FEMALE, new BigDecimal("171.5"),
                new BigDecimal("63.2"), new BigDecimal("1.7"),
                new BigDecimal("1490.11"), new BigDecimal("2020.24")), result);
        var request = ArgumentCaptor.forClass(CalorieCalcApiRequest.class);
        var connection = ArgumentCaptor.forClass(ApiConnectInfo.class);
        verify(api).callApi(request.capture(), connection.capture());
        assertEquals(new BigDecimal("1.7"), request.getValue().getLifeWorkMetabolism());
        assertEquals("https://node.example.test/calorie", connection.getValue().getUrlSupplier().get());
    }

    /**
     * HTTP通信をモックに差し替えて、Node APIの接続先を定義する。
     *
     * @param component
     *     検証対象の計算コンポーネント
     * @param api
     *     HTTP通信を扱うクライアントのモック
     * @param logs
     *     通信ログのモック
     */
    private void configure(Object component, Object api, ApiLogComponent logs) {
        var properties = new HealthInfoProperties("test-output", "https://node.example.test/",
                "https://dashboard.example.test/", "https://api.example.test/",
                "https://root.example.test/", "https://track.example.test/", false);
        ReflectionTestUtils.setField(component, "api", api);
        ReflectionTestUtils.setField(component, "apiLogComponent", logs);
        ReflectionTestUtils.setField(component, "prop", properties);
    }
}
