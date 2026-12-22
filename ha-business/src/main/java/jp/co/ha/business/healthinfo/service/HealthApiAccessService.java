package jp.co.ha.business.healthinfo.service;

import jp.co.ha.common.exception.BaseException;

/**
 * 利用者の状態と APIキーによる利用判定。
 *
 * @version 1.0.0
 */
public interface HealthApiAccessService {

    /**
     * API の利用可否を検証する。
     *
     * @param seqUserId
     *     ユーザID
     * @param apiKey
     *     提示された APIキー
     * @param registration
     *     登録処理だけ一時キーの消費を許可する
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    void checkApiUse(Long seqUserId, String apiKey, boolean registration) throws BaseException;
}
