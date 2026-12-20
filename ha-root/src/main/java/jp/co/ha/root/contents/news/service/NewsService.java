package jp.co.ha.root.contents.news.service;

import java.util.List;

import org.springframework.data.domain.Pageable;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.PagingView;
import jp.co.ha.root.contents.news.request.NewsEditApiRequest;
import jp.co.ha.root.contents.news.request.NewsEntryApiRequest;
import jp.co.ha.root.contents.news.response.NewsListApiResponse.News;

/**
 * お知らせ情報サービスインターフェース
 * 
 * @version 1.0.0
 */
public interface NewsService {

    /**
     * お知らせを削除する。
     *
     * @param id
     *     お知らせ情報 ID
     * @return 削除した場合は true
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    boolean deleteNews(Long id) throws BaseException;

    /**
     * お知らせを編集する。
     *
     * @param id
     *     お知らせ情報 ID
     * @param request
     *     編集内容
     * @return 更新した場合は true
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    boolean updateNews(Long id, NewsEditApiRequest request) throws BaseException;

    /**
     * お知らせ情報を登録する
     *
     * @param request
     *     おしらせ情報登録APIリクエスト
     * @throws BaseException
     *     お知らせ情報JSONのアップロードに失敗した場合
     */
    void createNews(NewsEntryApiRequest request) throws BaseException;

    /**
     * お知らせ情報リストを返す
     *
     * @param pageable
     *     対象ページの取得位置、件数、並び順を指定する条件
     * @return お知らせ情報リスト
     * @throws BaseException
     *     S3処理に失敗した場合
     */
    List<News> getNewsList(Pageable pageable) throws BaseException;

    /**
     * PagingViewを返す
     *
     * @param pageable
     *     対象ページの取得位置、件数、並び順を指定する条件
     * @return お知らせ一覧の総件数とページ情報
     */
    PagingView getPagingView(Pageable pageable);
}
