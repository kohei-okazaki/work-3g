package jp.co.ha.business.api.node;

import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import jp.co.ha.business.api.node.request.CalorieCalcApiRequest;
import jp.co.ha.business.api.node.response.BaseNodeApiResponse.Result;
import jp.co.ha.business.api.node.response.CalorieCalcApiResponse;
import jp.co.ha.business.api.node.type.NodeApiType;
import jp.co.ha.common.web.api.BaseApi;

/**
 * カロリー計算API<br>
 * <ul>
 * <li>基礎代謝量</li>
 * <li>1日の消費カロリー</li>
 * </ul>
 *
 * @version 1.0.0
 */
@Component
public class CalorieCalcApi
        extends BaseApi<CalorieCalcApiRequest, CalorieCalcApiResponse> {

    /**
     * 入力値や計算結果が通信ログに残らないようにクライアントを初期化する。
     *
     * @param restClientBuilder
     *     HTTPメッセージ変換が設定されたビルダー
     */
    public CalorieCalcApi(RestClient.Builder restClientBuilder) {
        super(restClientBuilder, false);
    }

    @Override
    public CalorieCalcApiResponse getResponse() {
        return new CalorieCalcApiResponse();
    }

    @Override
    public HttpMethod getHttpMethod() {
        return HttpMethod.GET;
    }

    @Override
    public String getApiName() {
        return NodeApiType.CALORIE.getApiNameType().getValue();
    }

    @Override
    public void bindErrorInfo(CalorieCalcApiResponse response, String errorMessage) {
        response.setResult(Result.FAILURE);
        response.setDetail("%sに失敗しました. %s".formatted(getApiName(), errorMessage));
    }

}
