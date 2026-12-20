package jp.co.ha.root.contents.news.service;

import jp.co.ha.common.exception.BaseException;

/**
 * お知らせ削除 API からの削除依頼の受付。
 *
 * @version 1.0.0
 */
public interface NewsDeleteApiService {

    /**
     * お知らせを削除する。
     *
     * @param seqNewsInfoId
     *     お知らせ情報ID
     * @return 削除した場合は true
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    boolean deleteNews(Long seqNewsInfoId) throws BaseException;
}
