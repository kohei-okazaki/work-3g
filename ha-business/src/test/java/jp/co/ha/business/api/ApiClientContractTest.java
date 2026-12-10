package jp.co.ha.business.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.web.client.RestClient;

import jp.co.ha.business.api.healthinfoapp.HealthInfoRegistApi;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.ResultType;
import jp.co.ha.business.api.node.BasicHealthInfoCalcApi;
import jp.co.ha.business.api.node.BreathingCapacityCalcApi;
import jp.co.ha.business.api.node.CalorieCalcApi;
import jp.co.ha.business.api.node.HealthCheckApi;
import jp.co.ha.business.api.node.response.BaseNodeApiResponse.Result;
import jp.co.ha.business.api.node.type.NodeApiType;
import jp.co.ha.business.api.root.type.RootApiType;
import jp.co.ha.business.api.track.HealthInfoMigrateApi;
import jp.co.ha.business.api.type.ApiNameType;
import jp.co.ha.common.web.api.BaseApi;
import jp.co.ha.common.web.form.BaseApiResponse;

/**
 * 外部APIクライアントのHTTPメソッド、ログ上のAPI名、通信失敗時の応答を検証する。
 *
 * @version 1.0.0
 */
public class ApiClientContractTest {

    /**
     * 健康管理APIのヘルスチェックではGETを使い、通信失敗の詳細を返すことを検証する。
     */
    @Test
    void appHealthCheckUsesGetAndMapsErrors() {
        var api = new jp.co.ha.business.api.healthinfoapp.HealthCheckApi(RestClient.builder());
        assertEndpoint(api, HttpMethod.GET, ApiNameType.HEALTH_CHECK);
        var response = api.getResponse();

        api.bindErrorInfo(response, "upstream unavailable");

        assertEquals(ResultType.FAILURE, response.getResultType());
        assertEquals("upstream unavailable", response.getErrorInfo().getDetail());
    }

    /**
     * 健康情報登録ではPOSTを使い、通信失敗時にはアプリのエラー形式へ変換することを検証する。
     */
    @Test
    void appHealthRegistrationUsesPostAndMapsErrors() {
        var api = new HealthInfoRegistApi(RestClient.builder());
        assertEndpoint(api, HttpMethod.POST, ApiNameType.HEALTH_INFO_REGIST);
        var response = api.getResponse();

        api.bindErrorInfo(response, "upstream unavailable");

        assertEquals(ResultType.FAILURE, response.getResultType());
        assertEquals("upstream unavailable", response.getErrorInfo().getDetail());
    }

    /**
     * 基礎健康情報計算APIがGETを使い、通信失敗の詳細を返すことを検証する。
     */
    @Test
    void basicHealthInfoCalcApiUsesGetAndMapsErrors() {
        var api = new BasicHealthInfoCalcApi(RestClient.builder());
        assertEndpoint(api, HttpMethod.GET, ApiNameType.NODE_API_BASIC);
        var response = api.getResponse();

        api.bindErrorInfo(response, "upstream unavailable");

        assertEquals(Result.FAILURE, response.getResult());
        assertTrue(response.getDetail().contains("upstream unavailable"));
    }

    /**
     * 肺活量計算APIがGETを使い、通信失敗の詳細を返すことを検証する。
     */
    @Test
    void breathingCapacityCalcApiUsesGetAndMapsErrors() {
        var api = new BreathingCapacityCalcApi(RestClient.builder());
        assertEndpoint(api, HttpMethod.GET, ApiNameType.NODE_API_BREATHING_CAPACITY);
        var response = api.getResponse();

        api.bindErrorInfo(response, "upstream unavailable");

        assertEquals(Result.FAILURE, response.getResult());
        assertTrue(response.getDetail().contains("upstream unavailable"));
    }

    /**
     * カロリー計算APIがGETを使い、通信失敗の詳細を返すことを検証する。
     */
    @Test
    void calorieCalcApiUsesGetAndMapsErrors() {
        var api = new CalorieCalcApi(RestClient.builder());
        assertEndpoint(api, HttpMethod.GET, ApiNameType.NODE_API_CALORIE);
        var response = api.getResponse();

        api.bindErrorInfo(response, "upstream unavailable");

        assertEquals(Result.FAILURE, response.getResult());
        assertTrue(response.getDetail().contains("upstream unavailable"));
    }

    /**
     * NodeヘルスチェックAPIがGETを使い、通信失敗の詳細を返すことを検証する。
     */
    @Test
    void nodeHealthCheckApiUsesGetAndMapsErrors() {
        var api = new HealthCheckApi(RestClient.builder());
        assertEndpoint(api, HttpMethod.GET, ApiNameType.NODE_API_HEALTH_CHECK);
        var response = api.getResponse();

        api.bindErrorInfo(response, "upstream unavailable");

        assertEquals(Result.FAILURE, response.getResult());
        assertTrue(response.getDetail().contains("upstream unavailable"));
    }

    /**
     * 管理者サイトのヘルスチェックがGETを使い、失敗コードを返すことを検証する。
     */
    @Test
    void rootHealthCheckUsesGetAndMapsErrors() {
        var api = new jp.co.ha.business.api.root.HealthCheckApi(RestClient.builder());
        assertEndpoint(api, HttpMethod.GET, ApiNameType.ROOT_API_HEALTH_CHECK);
        var response = api.getResponse();

        api.bindErrorInfo(response, "upstream unavailable");

        assertEquals("1", response.getResult().getValue());
    }

    /**
     * Trackへの健康情報連携が書き込み用のPOSTを選ぶことを検証する。
     */
    @Test
    void trackHealthMigrationUsesPost() {
        assertEndpoint(new HealthInfoMigrateApi(RestClient.builder()), HttpMethod.POST,
                ApiNameType.TRACK_API_MIGRATE_HEALTH_INFO);
    }

    /**
     * URLのパス名とログ上のAPI名が対応することを検証する。
     */
    @Test
    void resolvesApiNamesFromWireEndpointValues() {
        assertEquals(ApiNameType.NODE_API_BASIC, NodeApiType.of("basic").getApiNameType());
        assertEquals(ApiNameType.NODE_API_CALORIE, NodeApiType.of("calorie").getApiNameType());
        assertEquals(ApiNameType.NODE_API_BREATHING_CAPACITY,
                NodeApiType.of("breathing_capacity").getApiNameType());
        assertEquals(ApiNameType.ROOT_API_HEALTH_CHECK, RootApiType.of("healthcheck").getApiNameType());
        assertEquals(ApiNameType.HEALTH_INFO_REFERENCE, ApiNameType.of("健康管理API:健康情報照会API"));
    }

    /**
     * APIが指定されたHTTPメソッドとAPI名を公開し、呼び出しごとに応答を初期化することを検証する。
     *
     * @param api
     *     検証対象のAPIクライアント
     * @param method
     *     期待するHTTPメソッド
     * @param apiName
     *     期待するログ上のAPI名
     */
    private void assertEndpoint(BaseApi<?, ? extends BaseApiResponse> api, HttpMethod method, ApiNameType apiName) {
        assertEquals(method, api.getHttpMethod());
        assertEquals(apiName.getValue(), api.getApiName());
        assertNotSame(api.getResponse(), api.getResponse());
    }
}
