package jp.co.ha.business.component;

import static jp.co.ha.business.exception.BusinessErrorCode.BASIC_API_CONNECT_ERROR;

import org.springframework.stereotype.Component;

import jp.co.ha.business.api.node.BasicHealthInfoCalcApi;
import jp.co.ha.business.api.node.request.BasicHealthInfoCalcApiRequest;
import jp.co.ha.business.api.node.response.BaseNodeApiResponse.Result;
import jp.co.ha.business.api.node.response.BasicHealthInfoCalcApiResponse;
import jp.co.ha.business.api.node.type.NodeApiType;
import jp.co.ha.business.dto.ApiLogQueuePayload;
import jp.co.ha.business.io.file.properties.HealthInfoProperties;
import jp.co.ha.common.exception.ApiException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 基礎健康情報計算APIを呼び出し、リクエストとレスポンスを通信ログに記録する。
 *
 * @version 1.0.0
 */
@Component
public class BasicHealthInfoCalcApiComponent {

    /** 計算APIの通信ログを作成し、取り込みキューに登録するコンポーネント */
    private final ApiLogComponent apiLogComponent;
    /** 基礎健康情報計算の要求を送信して結果を受け取るAPIクライアント */
    private final BasicHealthInfoCalcApi api;
    /** 計算APIリクエストの送信先となる基底URLを参照するための設定 */
    private final HealthInfoProperties prop;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param apiLogComponent
     *     計算APIの通信ログを作成し、取り込みキューに登録するコンポーネント
     * @param api
     *     基礎健康情報計算の要求を送信して結果を受け取るAPIクライアント
     * @param prop
     *     計算APIリクエストの送信先となる基底URLを参照するための設定
     */
    public BasicHealthInfoCalcApiComponent(ApiLogComponent apiLogComponent,
            BasicHealthInfoCalcApi api, HealthInfoProperties prop) {
        this.apiLogComponent = apiLogComponent;
        this.api = api;
        this.prop = prop;
    }

    /**
     * 基礎健康情報計算APIを呼び出す
     *
     * @param apiRequest
     *     基礎健康情報計算APIリクエスト
     * @param transactionId
     *     トランザクションID
     * @return 基礎健康情報計算APIレスポンス
     * @throws BaseException
     *     API通信に失敗した場合
     */
    public BasicHealthInfoCalcApiResponse callBasicHealthInfoCalcApi(
            BasicHealthInfoCalcApiRequest apiRequest, String transactionId)
            throws BaseException {

        ApiConnectInfo connectInfo = new ApiConnectInfo()
                .withUrlSupplier(() -> prop.healthinfoNodeApiUrl()
                        + NodeApiType.BASIC.getValue());

        BasicHealthInfoCalcApiResponse apiResponse = api
                .callApi(apiRequest, connectInfo);

        ApiLogQueuePayload payload = apiLogComponent
                .getPayload4NodeApi(api, connectInfo, apiRequest,
                        apiResponse, transactionId);
        apiLogComponent.registQueue(payload);

        if (Result.SUCCESS != apiResponse.getResult()) {
            // 基礎健康情報計算APIの処理が成功以外の場合
            throw new ApiException(BASIC_API_CONNECT_ERROR, apiResponse.getDetail());
        }

        return apiResponse;

    }

}
