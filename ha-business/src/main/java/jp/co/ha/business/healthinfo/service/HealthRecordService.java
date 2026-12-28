package jp.co.ha.business.healthinfo.service;

import static jp.co.ha.common.exception.CommonErrorCode.DB_NO_DATA;
import static jp.co.ha.common.exception.CommonErrorCode.MULTIPLE_DATA;

import java.util.List;

import org.springframework.stereotype.Service;

import jp.co.ha.business.db.crud.HealthInfoSearchService;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.CollectionUtil;
import jp.co.ha.db.entity.HealthInfo;

/**
 * 本人の健康情報の一意性と所有者の確認。
 *
 * @version 1.0.0
 */
@Service
public class HealthRecordService {

    /** 健康情報検索 */
    private final HealthInfoSearchService healthInfoSearchService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param healthInfoSearchService
     *     健康情報検索
     */
    public HealthRecordService(HealthInfoSearchService healthInfoSearchService) {
        this.healthInfoSearchService = healthInfoSearchService;
    }

    /**
     * 本人の健康情報を一件取得する。
     *
     * @param seqHealthInfoId
     *     健康情報ID
     * @param seqUserId
     *     ユーザID
     * @return 照会対象
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    public HealthInfo requireRecord(Long seqHealthInfoId, Long seqUserId) throws BaseException {

        List<HealthInfo> healthInfoList = healthInfoSearchService
                .findByHealthInfoIdAndSeqUserId(seqHealthInfoId,
                        seqUserId);
        if (CollectionUtil.isEmpty(healthInfoList)) {
            throw new BusinessException(DB_NO_DATA,
                    "該当のレコードが見つかりません seq_health_info_id:%s, seq_user_id:%s".formatted(
                            seqHealthInfoId, seqUserId));
        } else if (CollectionUtil.isMultiple(healthInfoList)) {
            throw new BusinessException(MULTIPLE_DATA,
                    "該当のデータが複数存在します seq_health_info_id:%s, seq_user_id:%s".formatted(
                            seqHealthInfoId, seqUserId));
        }
        return healthInfoList.getFirst();
    }
}
