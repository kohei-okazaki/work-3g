package jp.co.ha.api.healthinfo.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.api.healthinfo.service.HealthInfoReferenceService;
import jp.co.ha.business.api.healthinfoapp.request.HealthInfoReferenceApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoReferenceApiResponse;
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
public class HealthInfoReferenceServiceImpl implements HealthInfoReferenceService {

    /** API の利用判定 */
    private final HealthApiAccessService access;
    /** 健康情報の業務処理 */
    private final HealthRecordService records;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param access
     *     API の利用判定
     * @param records
     *     健康情報の業務処理
     */
    public HealthInfoReferenceServiceImpl(HealthApiAccessService access,
            HealthRecordService records) {
        this.access = access;
        this.records = records;
    }

    @Override
    public void checkRequest(HealthInfoReferenceApiRequest request) throws BaseException {
        access.checkApiUse(request.getSeqUserId(), request.getApiKey());
    }

    @Override
    public void execute(HealthInfoReferenceApiRequest request,
            HealthInfoReferenceApiResponse response) throws BaseException {
        HealthInfo entity = records.requireRecord(request.getSeqHealthInfoId(),
                request.getSeqUserId());
        BaseAppApiResponse.Account account = new BaseAppApiResponse.Account();
        account.setSeqUserId(request.getSeqUserId());
        response.setAccount(account);

        HealthInfoReferenceApiResponse.HealthInfo healthInfo = new HealthInfoReferenceApiResponse.HealthInfo();
        BeanUtil.copy(entity, healthInfo);
        response.setHealthInfo(healthInfo);
    }
}
