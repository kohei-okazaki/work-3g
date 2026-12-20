package jp.co.ha.root.contents.news.service;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.root.contents.news.request.NewsEntryApiRequest;

/**
 * お知らせ登録リクエストの変換。
 *
 * @version 1.0.0
 */
public interface NewsEntryApiService {

    /**
     * お知らせ情報を登録する
     *
     * @param request
     *     おしらせ情報登録APIリクエスト
     * @throws BaseException
     *     お知らせ情報JSONのアップロードに失敗した場合
     */
    void createNews(NewsEntryApiRequest request) throws BaseException;
}
