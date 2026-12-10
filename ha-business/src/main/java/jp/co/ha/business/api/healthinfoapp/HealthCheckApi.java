package jp.co.ha.business.api.healthinfoapp;

import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import jp.co.ha.business.api.healthinfoapp.request.HealthCheckApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.ErrorInfo;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.ResultType;
import jp.co.ha.business.api.healthinfoapp.response.HealthCheckApiResponse;
import jp.co.ha.business.api.type.ApiNameType;
import jp.co.ha.common.web.api.BaseApi;

/**
 * ヘルスチェックAPI
 *
 * @version 1.0.0
 */
@Component
public class HealthCheckApi
        extends BaseApi<HealthCheckApiRequest, HealthCheckApiResponse> {

    /**
     * Spring Bootが構成したビルダーで外部APIクライアントを初期化する。
     *
     * @param restClientBuilder
     *     HTTPメッセージ変換が設定されたビルダー
     */
    public HealthCheckApi(RestClient.Builder restClientBuilder) {
        super(restClientBuilder);
    }

    @Override
    public HealthCheckApiResponse getResponse() {
        return new HealthCheckApiResponse();
    }

    @Override
    public HttpMethod getHttpMethod() {
        return HttpMethod.GET;
    }

    @Override
    public String getApiName() {
        return ApiNameType.HEALTH_CHECK.getValue();
    }

    @Override
    public void bindErrorInfo(HealthCheckApiResponse response, String errorMessage) {
        response.setResultType(ResultType.FAILURE);
        ErrorInfo errorInfo = new ErrorInfo();
        errorInfo.setDetail(errorMessage);
        response.setErrorInfo(errorInfo);
    }

}
