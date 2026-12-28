package jp.co.ha.business.healthinfo.service;

import static jp.co.ha.business.exception.BusinessErrorCode.HEALTH_INFO_REGIST_API_CONNECT_ERROR;

import java.util.List;
import java.util.function.Supplier;

import org.springframework.stereotype.Service;

import jp.co.ha.business.api.healthinfoapp.HealthInfoRegistApi;
import jp.co.ha.business.api.healthinfoapp.request.HealthInfoRegistApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.ResultType;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.healthinfo.dto.HealthInfoDto;
import jp.co.ha.business.io.file.properties.HealthInfoProperties;
import jp.co.ha.common.exception.ApiException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 健康情報の登録依頼と通信ログの記録。
 *
 * @version 1.0.0
 */
@Service
public class HealthSubmissionService {

    /** 登録専用の一時キー発行 */
    private final HealthApiKeyService healthApiKeyService;
    /** 通信ログ */
    private final ApiLogComponent apiLogComponent;
    /** 登録 API */
    private final HealthInfoRegistApi api;
    /** 接続先 */
    private final HealthInfoProperties properties;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param healthApiKeyService
     *     登録専用の一時キー発行
     * @param apiLogComponent
     *     通信ログ
     * @param api
     *     登録 API
     * @param properties
     *     接続先
     */
    public HealthSubmissionService(HealthApiKeyService healthApiKeyService,
            ApiLogComponent apiLogComponent,
            HealthInfoRegistApi api,
            HealthInfoProperties properties) {
        this.healthApiKeyService = healthApiKeyService;
        this.apiLogComponent = apiLogComponent;
        this.api = api;
        this.properties = properties;
    }

    /**
     * 単票を登録し、失敗した場合は API エラーを通知する。
     *
     * @param dto
     *     計測値
     * @param seqUserId
     *     ユーザID
     * @return 登録結果
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    public HealthInfoRegistApiResponse submit(HealthInfoDto dto, Long seqUserId) throws BaseException {
        ApiConnectInfo connection = connection(seqUserId);
        HealthInfoRegistApiRequest request = new HealthInfoRegistApiRequest();
        request.setHeight(dto.height());
        request.setWeight(dto.weight());
        request.setBodyFatPercentage(dto.composition().bodyFatPercentage());
        request.setMuscleMass(dto.composition().muscleMass());
        request.setWaistCircumference(dto.composition().waistCircumference());
        HealthInfoRegistApiResponse response = send(request, connection);
        if (ResultType.SUCCESS != response.getResultType()) {
            throw new ApiException(HEALTH_INFO_REGIST_API_CONNECT_ERROR,
                    response.getErrorInfo().getDetail());
        }
        return response;
    }

    /**
     * 同じ利用者の明細を順に送信し、成功行数を集計する。
     *
     * @param requests
     *     利用者の取得後、最初の送信前に全明細を変換する処理
     * @param seqUserId
     *     ユーザID
     * @return 登録成功件数
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    public int submitAll(Supplier<List<HealthInfoRegistApiRequest>> requests, Long seqUserId)
            throws BaseException {
        // 従来どおり変換前に所有者を確認し、2件目以降は送信ごとに新しいキーを使う。
        ApiConnectInfo first = connection(seqUserId);
        int count = 0;
        var items = requests.get();
        for (int i = 0; i < items.size(); i++) {
            if (send(items.get(i), i == 0 ? first : connection(seqUserId)).getResultType() == ResultType.SUCCESS) {
                count++;
            }
        }
        return count;
    }

    /**
     * 送信する明細ごとに登録専用の一時キーを発行する。
     *
     * @param seqUserId
     *     ユーザID
     * @return 登録先と認証ヘッダー
     * @throws BaseException
     *     登録対象が存在しない場合
     */
    private ApiConnectInfo connection(Long seqUserId) throws BaseException {
        return new ApiConnectInfo()
                .withHeader(ApiConnectInfo.X_API_KEY, healthApiKeyService.issueRegistration(seqUserId))
                .withUrlSupplier(() -> properties.healthInfoApiUrl() + seqUserId + "/healthinfo");
    }

    /**
     * 行ごとに採番し、成否にかかわらず受信した応答をキューに記録する。
     *
     * @param request
     *     送信内容
     * @param connection
     *     利用者ごとの接続情報
     * @return 登録結果
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    private HealthInfoRegistApiResponse send(HealthInfoRegistApiRequest request,
            ApiConnectInfo connection) throws BaseException {
        String transactionId = apiLogComponent.transactionId();
        request.setTransactionId(transactionId);
        HealthInfoRegistApiResponse response = api.callApi(request, connection);
        apiLogComponent.registQueue(apiLogComponent.getPayload4AppApi(
                api, connection, request, response, transactionId));
        return response;
    }
}
