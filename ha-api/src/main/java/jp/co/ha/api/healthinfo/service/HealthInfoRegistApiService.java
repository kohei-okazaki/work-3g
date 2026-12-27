package jp.co.ha.api.healthinfo.service;

import org.springframework.stereotype.Service;

import jp.co.ha.api.common.BaseAppApiService;
import jp.co.ha.business.api.healthinfoapp.request.HealthInfoRegistApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.business.dto.BodyComposition;
import jp.co.ha.business.healthinfo.service.HealthApiAccessService;
import jp.co.ha.business.healthinfo.service.HealthRegistrationService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.db.entity.HealthInfo;

/**
 * 健康情報登録APIで受け付けた身長・体重を基に基礎健康情報を計算し、登録結果を返す。
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoRegistApiService
        implements BaseAppApiService<HealthInfoRegistApiRequest, HealthInfoRegistApiResponse> {

    /** API の利用判定 */
    private final HealthApiAccessService healthApiAccessService;
    /** 健康情報の業務処理 */
    private final HealthRegistrationService healthRegistrationService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param healthApiAccessService
     *     API の利用判定
     * @param healthRegistrationService
     *     健康情報の業務処理
     */
    public HealthInfoRegistApiService(HealthApiAccessService healthApiAccessService,
            HealthRegistrationService healthRegistrationService) {
        this.healthApiAccessService = healthApiAccessService;
        this.healthRegistrationService = healthRegistrationService;
    }

    @Override
    public void checkRequest(HealthInfoRegistApiRequest request) throws BaseException {
        healthApiAccessService.checkApiUse(request.getSeqUserId(), request.getApiKey(), true);
    }

    @Override
    public void execute(HealthInfoRegistApiRequest request,
            HealthInfoRegistApiResponse response) throws BaseException {
        if (request.getTransactionId() == null) {
            request.setTransactionId(healthRegistrationService.transactionId());
        }
        HealthInfo entity = healthRegistrationService.register(request.getSeqUserId(), request.getHeight(),
                request.getWeight(), request.getTransactionId(),
                new BodyComposition(request.getBodyFatPercentage(), request.getMuscleMass(),
                        request.getWaistCircumference()));
        response.setDashboardUserResponse(new BaseAppApiResponse.DashboardUserResponse(request.getSeqUserId()));

        HealthInfoRegistApiResponse.HealthInfo healthInfo = new HealthInfoRegistApiResponse.HealthInfo();
        BeanUtil.copy(entity, healthInfo);
        healthInfo.setBodyFatMass(BodyComposition.fatMass(entity.getWeight(), entity.getBodyFatPercentage()));
        healthInfo.setLeanBodyMass(BodyComposition.leanMass(entity.getWeight(), entity.getBodyFatPercentage()));
        response.setHealthInfo(healthInfo);
    }
}
