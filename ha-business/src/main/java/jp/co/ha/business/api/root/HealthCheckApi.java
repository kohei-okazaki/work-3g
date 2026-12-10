package jp.co.ha.business.api.root;

import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import jp.co.ha.business.api.root.request.HealthCheckApiRequest;
import jp.co.ha.business.api.root.response.BaseRootApiResponse.Result;
import jp.co.ha.business.api.root.response.HealthCheckApiResponse;
import jp.co.ha.business.api.root.type.RootApiType;
import jp.co.ha.common.web.api.BaseApi;

/**
 * 管理者用API.ヘルスチェックAPI<br>
 *
 * @version 1.0.0
 */
@Component("rootHealthCheckApi")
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
        return RootApiType.HEALTH_CHECK.getApiNameType().getValue();
    }

    @Override
    public void bindErrorInfo(HealthCheckApiResponse response,
            String errorMessage) {
        response.setResult(Result.FAILURE);
    }

}
