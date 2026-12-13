package jp.co.ha.business.component;

import static jp.co.ha.business.exception.BusinessErrorCode.CALORIE_API_CONNECT_ERROR;

import org.springframework.stereotype.Component;

import jp.co.ha.business.api.node.CalorieCalcApi;
import jp.co.ha.business.api.node.request.CalorieCalcApiRequest;
import jp.co.ha.business.api.node.response.BaseNodeApiResponse.Result;
import jp.co.ha.business.api.node.response.CalorieCalcApiResponse;
import jp.co.ha.business.api.node.type.NodeApiType;
import jp.co.ha.business.dto.ApiLogQueuePayload;
import jp.co.ha.business.dto.CalorieCalcParam;
import jp.co.ha.business.dto.CalorieCalcResult;
import jp.co.ha.business.io.file.properties.HealthInfoProperties;
import jp.co.ha.common.exception.ApiException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * カロリー計算APIを呼び出し、リクエストとレスポンスを通信ログに記録する。
 *
 * @version 1.0.0
 */
@Component
public class CalorieApiComponent {

    /** 計算APIの通信ログを作成し、取り込みキューに登録するコンポーネント */
    private final ApiLogComponent apiLogComponent;
    /** カロリー計算の要求を送信して結果を受け取るAPIクライアント */
    private final CalorieCalcApi api;
    /** 計算APIリクエストの送信先となる基底URLを参照するための設定 */
    private final HealthInfoProperties prop;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param apiLogComponent
     *     計算APIの通信ログを作成し、取り込みキューに登録するコンポーネント
     * @param api
     *     カロリー計算の要求を送信して結果を受け取るAPIクライアント
     * @param prop
     *     計算APIリクエストの送信先となる基底URLを参照するための設定
     */
    public CalorieApiComponent(ApiLogComponent apiLogComponent, CalorieCalcApi api,
            HealthInfoProperties prop) {
        this.apiLogComponent = apiLogComponent;
        this.api = api;
        this.prop = prop;
    }

    /**
     * カロリー計算処理を行う
     *
     * @param param
     *     年齢、性別、身長、体重、生活活動代謝の入力値
     * @return 入力条件、基礎代謝、一日の消費カロリーを含む結果
     * @throws BaseException
     *     カロリー計算APIの処理が成功以外
     */
    public CalorieCalcResult calc(CalorieCalcParam param)
            throws BaseException {

        // API通信ログ.トランザクションIDを採番
        String transactionId = apiLogComponent.transactionId();

        // カロリー計算API実施
        CalorieCalcApiResponse apiResponse = callCalorieCalcApi(param,
                transactionId);

        return new CalorieCalcResult(
                param.age(),
                param.gender(),
                param.height(),
                param.weight(),
                param.lifeWorkMetabolism(),
                apiResponse.getCalorieCalcResult().getBaseMetabolism(),
                apiResponse.getCalorieCalcResult().getLostCaloriePerDay());
    }

    /**
     * カロリー計算APIを呼び出す
     *
     * @param param
     *     年齢、性別、身長、体重、生活活動代謝の入力値
     * @param transactionId
     *     トランザクションID
     * @return カロリー計算APIレスポンス
     * @throws BaseException
     *     API通信に失敗した場合
     */
    private CalorieCalcApiResponse callCalorieCalcApi(CalorieCalcParam param,
            String transactionId) throws BaseException {

        CalorieCalcApiRequest request = new CalorieCalcApiRequest();
        request.setAge(param.age());
        request.setGenderType(param.gender());
        request.setHeight(param.height());
        request.setWeight(param.height());
        request.setLifeWorkMetabolism(param.lifeWorkMetabolism());

        ApiConnectInfo connectInfo = new ApiConnectInfo()
                .withUrlSupplier(() -> prop.healthinfoNodeApiUrl()
                        + NodeApiType.CALORIE.getValue());

        CalorieCalcApiResponse response = api.callApi(request, connectInfo);

        ApiLogQueuePayload payload = apiLogComponent
                .getPayload4NodeApi(api, connectInfo, request, response, transactionId);
        apiLogComponent.registQueue(payload);

        if (Result.SUCCESS != response.getResult()) {
            // カロリー計算APIの処理が成功以外の場合
            throw new ApiException(CALORIE_API_CONNECT_ERROR, response.getDetail());
        }

        return response;
    }

}
