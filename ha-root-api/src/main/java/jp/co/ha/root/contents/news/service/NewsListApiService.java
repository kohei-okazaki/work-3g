package jp.co.ha.root.contents.news.service;

import static jp.co.ha.common.db.SelectOption.SortType.DESC;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import jp.co.ha.business.news.dto.NewsDto;
import jp.co.ha.business.news.service.NewsPublicationService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.PagingView;
import jp.co.ha.common.util.PagingViewFactory;
import jp.co.ha.db.entity.NewsInfo;
import jp.co.ha.root.contents.news.response.NewsListApiResponse;
import jp.co.ha.root.contents.news.response.NewsListApiResponse.News;

/**
 * お知らせ一覧の取得条件と応答の変換。
 *
 * @version 1.0.0
 */
@Service
public class NewsListApiService {

    /** お知らせの検索 */
    private final NewsPublicationService newsPublicationService;

    /**
     * お知らせの検索を行う業務サービスを受け取る。
     *
     * @param newsPublicationService
     *     お知らせの検索
     */
    NewsListApiService(NewsPublicationService newsPublicationService) {
        this.newsPublicationService = newsPublicationService;
    }

    /**
     * お知らせ情報リストを返す
     *
     * @param pageable
     *     対象ページの取得位置、件数、並び順を指定する条件
     * @return お知らせ情報リスト
     * @throws BaseException
     *     S3処理に失敗した場合
     */
    public List<News> getNewsList(Pageable pageable) throws BaseException {

        SelectOption selectOption = new SelectOptionBuilder()
                .orderBy("SEQ_NEWS_INFO_ID", DESC)
                .pageable(pageable)
                .build();

        List<News> list = new ArrayList<>();

        // おしらせ情報 取得
        for (NewsInfo entity : newsPublicationService.findAll(selectOption)) {
            NewsListApiResponse.News news = new NewsListApiResponse.News();
            news.setSeqNewsInfoId(entity.getSeqNewsInfoId());
            news.setRegDate(entity.getRegDate());
            news.setUpdateDate(entity.getUpdateDate());

            // S3からお知らせJSONを取得
            NewsDto dto = newsPublicationService.getNewsDto(entity.getS3Key());
            news.setTitle(dto.getTitle());
            news.setDate(dto.getDate());
            news.setDetail(dto.getDetail());

            NewsListApiResponse.Tag tag = new NewsListApiResponse.Tag();
            tag.setColor(dto.getTag().getColor());
            tag.setName(dto.getTag().getName());
            news.setTag(tag);
            list.add(news);
        }

        return list;
    }

    /**
     * PagingViewを返す
     *
     * @param pageable
     *     対象ページの取得位置、件数、並び順を指定する条件
     * @return お知らせ一覧の総件数とページ情報
     */
    public PagingView getPagingView(Pageable pageable) {
        return PagingViewFactory.getPageView(pageable, "news?page", newsPublicationService.count());
    }
}
