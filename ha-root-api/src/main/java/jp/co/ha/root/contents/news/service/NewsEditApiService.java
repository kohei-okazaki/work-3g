package jp.co.ha.root.contents.news.service;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.root.contents.news.request.NewsEditApiRequest;

/**
 * お知らせ編集リクエストの変換。
 *
 * @version 1.0.0
 */
public interface NewsEditApiService {

    /**
     * お知らせを編集する。
     *
     * @param seqNewsInfoId
     *     お知らせ情報ID
     * @param request
     *     編集内容
     * @return 更新した場合は true
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    boolean updateNews(Long seqNewsInfoId, NewsEditApiRequest request) throws BaseException;
}
