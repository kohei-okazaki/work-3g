package jp.co.ha.business.healthinfo.service;

import jp.co.ha.common.exception.BaseException;

/**
 * 利用者の状態と API キーによる利用判定。
 *
 * @version 1.0.0
 */
public interface HealthApiAccessService {

    /**
     * API の利用可否を検証する。
     *
     * @param seqUserId
     *     利用者 ID
     * @param apiKey
     *     提示された API キー
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    void checkApiUse(Long seqUserId, String apiKey) throws BaseException;
}
