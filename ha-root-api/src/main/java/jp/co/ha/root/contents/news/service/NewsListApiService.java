package jp.co.ha.root.contents.news.service;

import java.util.List;

import org.springframework.data.domain.Pageable;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.PagingView;
import jp.co.ha.root.contents.news.response.NewsListApiResponse.News;

/**
 * お知らせ一覧の取得条件と応答の変換。
 *
 * @version 1.0.0
 */
public interface NewsListApiService {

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
