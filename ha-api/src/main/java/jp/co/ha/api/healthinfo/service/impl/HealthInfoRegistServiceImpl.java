package jp.co.ha.api.healthinfo.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.api.healthinfo.service.HealthInfoRegistService;
import jp.co.ha.business.api.healthinfoapp.request.HealthInfoRegistApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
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
public class HealthInfoRegistServiceImpl implements HealthInfoRegistService {

    /** API の利用判定 */
    private final HealthApiAccessService access;
    /** 健康情報の業務処理 */
    private final HealthRegistrationService records;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param access
     *     API の利用判定
     * @param records
     *     健康情報の業務処理
     */
    public HealthInfoRegistServiceImpl(HealthApiAccessService access,
            HealthRegistrationService records) {
        this.access = access;
        this.records = records;
    }

    @Override
    public void checkRequest(HealthInfoRegistApiRequest request) throws BaseException {
        access.checkApiUse(request.getSeqUserId(), request.getApiKey());
    }

    @Override
    public void execute(HealthInfoRegistApiRequest request,
            HealthInfoRegistApiResponse response) throws BaseException {
        if (request.getTransactionId() == null) {
            request.setTransactionId(records.transactionId());
        }
        HealthInfo entity = records.register(request.getSeqUserId(), request.getHeight(),
                request.getWeight(), request.getTransactionId());
        BaseAppApiResponse.Account account = new BaseAppApiResponse.Account();
        account.setSeqUserId(request.getSeqUserId());
        response.setAccount(account);

        HealthInfoRegistApiResponse.HealthInfo healthInfo = new HealthInfoRegistApiResponse.HealthInfo();
        BeanUtil.copy(entity, healthInfo);
        response.setHealthInfo(healthInfo);
    }
}
