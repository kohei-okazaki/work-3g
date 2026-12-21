package jp.co.ha.business.healthinfo.service.impl;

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
import jp.co.ha.business.healthinfo.service.HealthSubmissionService;
import jp.co.ha.business.io.file.properties.HealthInfoProperties;
import jp.co.ha.business.user.service.DashboardUserAccountService;
import jp.co.ha.common.exception.ApiException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.web.api.ApiConnectInfo;
import jp.co.ha.db.entity.DashboardUserInfo;

/**
 * 健康情報の登録依頼と通信ログの記録の実装。
 *
 * @version 1.0.0
 */
@Service
public class HealthSubmissionServiceImpl implements HealthSubmissionService {

    /** 登録対象の利用者 */
    private final DashboardUserAccountService dashboardUserAccountService;
    /** 通信ログ */
    private final ApiLogComponent apiLogComponent;
    /** 登録 API */
    private final HealthInfoRegistApi api;
    /** 接続先 */
    private final HealthInfoProperties properties;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param dashboardUserAccountService
     *     登録対象の利用者
     * @param apiLogComponent
     *     通信ログ
     * @param api
     *     登録 API
     * @param properties
     *     接続先
     */
    public HealthSubmissionServiceImpl(DashboardUserAccountService dashboardUserAccountService,
            ApiLogComponent apiLogComponent,
            HealthInfoRegistApi api,
            HealthInfoProperties properties) {
        this.dashboardUserAccountService = dashboardUserAccountService;
        this.apiLogComponent = apiLogComponent;
        this.api = api;
        this.properties = properties;
    }

    @Override
    public HealthInfoRegistApiResponse submit(HealthInfoDto dto, Long seqUserId) throws BaseException {
        ApiConnectInfo connection = connection(seqUserId);
        HealthInfoRegistApiRequest request = new HealthInfoRegistApiRequest();
        request.setHeight(dto.height());
        request.setWeight(dto.weight());
        HealthInfoRegistApiResponse response = send(request, connection);
        if (ResultType.SUCCESS != response.getResultType()) {
            throw new ApiException(HEALTH_INFO_REGIST_API_CONNECT_ERROR,
                    response.getErrorInfo().getDetail());
        }
        return response;
    }

    @Override
    public int submitAll(Supplier<List<HealthInfoRegistApiRequest>> requests, Long seqUserId)
            throws BaseException {
        ApiConnectInfo connection = connection(seqUserId);
        int count = 0;
        for (HealthInfoRegistApiRequest item : requests.get()) {
            if (send(item, connection).getResultType() == ResultType.SUCCESS) {
                count++;
            }
        }
        return count;
    }

    /**
     * 一回の申請につき一度だけ所有者と接続情報を取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @return 登録先と認証ヘッダー
     */
    private ApiConnectInfo connection(Long seqUserId) {
        DashboardUserInfo user = dashboardUserAccountService.findById(seqUserId).get();
        return new ApiConnectInfo()
                .withHeader(ApiConnectInfo.X_API_KEY, user.getApiKey())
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
