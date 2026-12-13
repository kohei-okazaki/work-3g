package jp.co.ha.business.api.healthinfoapp.service.impl;

import static jp.co.ha.common.exception.CommonErrorCode.DB_NO_DATA;
import static jp.co.ha.common.exception.CommonErrorCode.MULTIPLE_DATA;

import java.util.List;

import org.springframework.stereotype.Service;

import jp.co.ha.business.api.healthinfoapp.request.HealthInfoReferenceApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoReferenceApiResponse;
import jp.co.ha.business.api.healthinfoapp.service.CommonService;
import jp.co.ha.business.api.healthinfoapp.service.HealthInfoReferenceService;
import jp.co.ha.business.component.UserComponent;
import jp.co.ha.business.db.crud.read.HealthInfoSearchService;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.common.util.CollectionUtil;
import jp.co.ha.db.entity.HealthInfo;

/**
 * 認証済みユーザの健康情報を指定されたIDで検索し、照会APIのレスポンスに変換する。
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoReferenceServiceImpl extends CommonService
        implements HealthInfoReferenceService {

    /** 照会対象の健康情報をユーザIDと健康情報IDで検索するサービス */
    private final HealthInfoSearchService healthInfoSearchService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param userComponent
     *     API利用が有効なアカウントの検索に使用するコンポーネント
     * @param healthInfoSearchService
     *     照会対象の健康情報をユーザIDと健康情報IDで検索するサービス
     */
    public HealthInfoReferenceServiceImpl(UserComponent userComponent,
            HealthInfoSearchService healthInfoSearchService) {
        super(userComponent);
        this.healthInfoSearchService = healthInfoSearchService;
    }

    @Override
    public void checkRequest(HealthInfoReferenceApiRequest request) throws BaseException {

        // API利用判定
        checkApiUse(request);
    }

    @Override
    public void execute(HealthInfoReferenceApiRequest request,
            HealthInfoReferenceApiResponse response) throws BaseException {

        List<HealthInfo> healthInfoList = healthInfoSearchService
                .findByHealthInfoIdAndSeqUserId(request.getSeqHealthInfoId(),
                        request.getSeqUserId());
        if (CollectionUtil.isEmpty(healthInfoList)) {
            throw new BusinessException(DB_NO_DATA,
                    "該当のレコードが見つかりません seq_health_info_id:%s, seq_user_id:%s".formatted(
                            request.getSeqHealthInfoId(), request.getSeqUserId()));
        } else if (CollectionUtil.isMultiple(healthInfoList)) {
            throw new BusinessException(MULTIPLE_DATA,
                    "該当のデータが複数存在します seq_health_info_id:%s, seq_user_id:%s".formatted(
                            request.getSeqHealthInfoId(), request.getSeqUserId()));
        }

        HealthInfo entity = healthInfoList.getFirst();
        {
            BaseAppApiResponse.Account account = new BaseAppApiResponse.Account();
            account.setSeqUserId(request.getSeqUserId());
            response.setAccount(account);
        }
        {
            HealthInfoReferenceApiResponse.HealthInfo healthInfo = new HealthInfoReferenceApiResponse.HealthInfo();
            BeanUtil.copy(entity, healthInfo);
            response.setHealthInfo(healthInfo);
        }

    }

}
