package jp.co.ha.business.healthinfo.service;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.entity.HealthInfo;

/**
 * 本人の健康情報の一意性と所有者の確認。
 *
 * @version 1.0.0
 */
public interface HealthRecordService {

    /**
     * 本人の健康情報を一件取得する。
     *
     * @param seqHealthInfoId
     *     健康情報 ID
     * @param seqUserId
     *     利用者 ID
     * @return 照会対象
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    HealthInfo requireRecord(Long seqHealthInfoId, Long seqUserId) throws BaseException;
}
