package jp.co.ha.api.healthinfo.service;

import org.springframework.stereotype.Service;

import jp.co.ha.api.common.BaseAppApiService;
import jp.co.ha.business.api.healthinfoapp.request.HealthInfoReferenceApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoReferenceApiResponse;
import jp.co.ha.business.dto.BodyComposition;
import jp.co.ha.business.healthinfo.service.HealthApiAccessService;
import jp.co.ha.business.healthinfo.service.HealthRecordService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.db.entity.HealthInfo;

/**
 * 認証済みユーザの健康情報を指定されたIDで検索し、照会APIのレスポンスに変換する。
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoReferenceApiService
        implements BaseAppApiService<HealthInfoReferenceApiRequest, HealthInfoReferenceApiResponse> {

    /** API の利用判定 */
    private final HealthApiAccessService healthApiAccessService;
    /** 健康情報の業務処理 */
    private final HealthRecordService healthRecordService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param healthApiAccessService
     *     API の利用判定
     * @param healthRecordService
     *     健康情報の業務処理
     */
    public HealthInfoReferenceApiService(HealthApiAccessService healthApiAccessService,
            HealthRecordService healthRecordService) {
        this.healthApiAccessService = healthApiAccessService;
        this.healthRecordService = healthRecordService;
    }

    @Override
    public void checkRequest(HealthInfoReferenceApiRequest request) throws BaseException {
        healthApiAccessService.checkApiUse(request.getSeqUserId(), request.getApiKey(), false);
    }

    @Override
    public void execute(HealthInfoReferenceApiRequest request,
            HealthInfoReferenceApiResponse response) throws BaseException {
        HealthInfo entity = healthRecordService.requireRecord(request.getSeqHealthInfoId(),
                request.getSeqUserId());
        response.setDashboardUserResponse(new BaseAppApiResponse.DashboardUserResponse(request.getSeqUserId()));

        HealthInfoReferenceApiResponse.HealthInfo healthInfo = new HealthInfoReferenceApiResponse.HealthInfo();
        BeanUtil.copy(entity, healthInfo);
        healthInfo.setBodyFatMass(BodyComposition.fatMass(entity.getWeight(), entity.getBodyFatPercentage()));
        healthInfo.setLeanBodyMass(BodyComposition.leanMass(entity.getWeight(), entity.getBodyFatPercentage()));
        response.setHealthInfo(healthInfo);
    }
}
