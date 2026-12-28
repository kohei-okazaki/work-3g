package jp.co.ha.business.breathingcapacity.service;

import static jp.co.ha.business.exception.BusinessErrorCode.BREATHING_API_CONNECT_ERROR;

import org.springframework.stereotype.Service;

import jp.co.ha.business.api.node.BreathingCapacityCalcApi;
import jp.co.ha.business.api.node.request.BreathingCapacityCalcApiRequest;
import jp.co.ha.business.api.node.response.BaseNodeApiResponse.Result;
import jp.co.ha.business.api.node.response.BreathingCapacityCalcApiResponse;
import jp.co.ha.business.api.node.response.BreathingCapacityCalcApiResponse.BreathingCapacityCalcResult;
import jp.co.ha.business.api.node.type.NodeApiType;
import jp.co.ha.business.breathingcapacity.dto.BreathingCapacityParam;
import jp.co.ha.business.breathingcapacity.dto.BreathingCapacityResult;
import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.dto.ApiLogQueuePayload;
import jp.co.ha.business.io.file.properties.HealthInfoProperties;
import jp.co.ha.common.exception.ApiException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 肺活量計算APIを呼び出し、入力値と計算結果を除いた通信概要を記録する。
 *
 * @version 1.0.0
 */
@Service
public class BreathingCapacityCalculationService {

    /** 計算APIの通信ログを作成し、取り込みキューに登録するコンポーネント */
    private final ApiLogComponent apiLogComponent;
    /** 肺活量計算の要求を送信して結果を受け取るAPIクライアント */
    private final BreathingCapacityCalcApi api;
    /** 計算APIリクエストの送信先となる基底URLを参照するための設定 */
    private final HealthInfoProperties prop;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param apiLogComponent
     *     計算APIの通信ログを作成し、取り込みキューに登録するコンポーネント
     * @param api
     *     肺活量計算の要求を送信して結果を受け取るAPIクライアント
     * @param prop
     *     計算APIリクエストの送信先となる基底URLを参照するための設定
     */
    public BreathingCapacityCalculationService(ApiLogComponent apiLogComponent,
            BreathingCapacityCalcApi api, HealthInfoProperties prop) {
        this.apiLogComponent = apiLogComponent;
        this.api = api;
        this.prop = prop;
    }

    /**
     * 肺活量計算処理を行う
     *
     * @param param
     *     年齢、性別、身長の入力値
     * @return 入力条件、予測肺活量、肺活量の割合を含む結果
     * @throws BaseException
     *     肺活量計算APIの処理が成功以外
     */
    public BreathingCapacityResult calc(BreathingCapacityParam param)
            throws BaseException {

        // API通信ログ.トランザクションIDを採番
        String transactionId = apiLogComponent.transactionId();

        // 肺活量計算API実施
        BreathingCapacityCalcApiResponse apiResponse = callBreathingCapacityCalcApi(param,
                transactionId);

        BreathingCapacityCalcResult result = apiResponse.getBreathingCapacityCalcResult();

        return new BreathingCapacityResult(
                param.age(),
                param.gender(),
                param.height(),
                result.getPredictBreathingCapacity(),
                result.getBreathingCapacityPercentage());
    }

    /**
     * 肺活量計算APIを呼び出す
     *
     * @param param
     *     肺活量計算画面入力パラメータ
     * @param transactionId
     *     トランザクションID
     * @return 肺活量計算APIレスポンス
     * @throws BaseException
     *     API通信に失敗した場合
     */
    private BreathingCapacityCalcApiResponse callBreathingCapacityCalcApi(
            BreathingCapacityParam param, String transactionId) throws BaseException {

        BreathingCapacityCalcApiRequest request = new BreathingCapacityCalcApiRequest();
        request.setAge(param.age());
        request.setGenderType(param.gender());
        request.setHeight(param.height());

        ApiConnectInfo connectInfo = new ApiConnectInfo()
                .withUrlSupplier(() -> prop.healthinfoNodeApiUrl()
                        + NodeApiType.BREATHING_CAPACITY.getValue());

        BreathingCapacityCalcApiResponse response = api.callApi(request, connectInfo);

        ApiLogQueuePayload payload = apiLogComponent
                .getPayload4NodeApi(api, connectInfo, request, response, transactionId);
        apiLogComponent.registQueue(payload);

        if (Result.SUCCESS != response.getResult()) {
            // 肺活量計算APIの処理が成功以外の場合
            throw new ApiException(BREATHING_API_CONNECT_ERROR, response.getDetail());
        }

        return response;
    }

}
