package jp.co.ha.business.api.node;

import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import jp.co.ha.business.api.node.request.BasicHealthInfoCalcApiRequest;
import jp.co.ha.business.api.node.response.BaseNodeApiResponse.Result;
import jp.co.ha.business.api.node.response.BasicHealthInfoCalcApiResponse;
import jp.co.ha.business.api.node.type.NodeApiType;
import jp.co.ha.common.web.api.BaseApi;

/**
 * 基礎健康情報計算API<br>
 * <ul>
 * <li>BMI</li>
 * <li>標準体重</li>
 * </ul>
 *
 * @version 1.0.0
 */
@Component
public class BasicHealthInfoCalcApi
        extends BaseApi<BasicHealthInfoCalcApiRequest, BasicHealthInfoCalcApiResponse> {

    /**
     * 入力値や計算結果が通信ログに残らないようにクライアントを初期化する。
     *
     * @param restClientBuilder
     *     HTTPメッセージ変換が設定されたビルダー
     */
    public BasicHealthInfoCalcApi(RestClient.Builder restClientBuilder) {
        super(restClientBuilder, false);
    }

    @Override
    public BasicHealthInfoCalcApiResponse getResponse() {
        return new BasicHealthInfoCalcApiResponse();
    }

    @Override
    public HttpMethod getHttpMethod() {
        return HttpMethod.GET;
    }

    @Override
    public String getApiName() {
        return NodeApiType.BASIC.getApiNameType().getValue();
    }

    @Override
    public void bindErrorInfo(BasicHealthInfoCalcApiResponse response,
            String errorMessage) {
        response.setResult(Result.FAILURE);
        response.setDetail("%sに失敗しました. %s".formatted(getApiName(), errorMessage));
    }

}
