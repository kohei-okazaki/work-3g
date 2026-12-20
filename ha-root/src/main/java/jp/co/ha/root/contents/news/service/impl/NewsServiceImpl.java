package jp.co.ha.root.contents.news.service.impl;

import static jp.co.ha.common.db.SelectOption.SortType.DESC;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import jp.co.ha.business.news.dto.NewsDto;
import jp.co.ha.business.news.service.NewsMaintenanceService;
import jp.co.ha.business.news.service.NewsPublicationService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.common.util.PagingView;
import jp.co.ha.common.util.PagingViewFactory;
import jp.co.ha.db.entity.NewsInfo;
import jp.co.ha.root.contents.news.request.NewsEditApiRequest;
import jp.co.ha.root.contents.news.request.NewsEntryApiRequest;
import jp.co.ha.root.contents.news.response.NewsListApiResponse;
import jp.co.ha.root.contents.news.response.NewsListApiResponse.News;
import jp.co.ha.root.contents.news.service.NewsService;

/**
 * お知らせ情報サービス実装クラス
 * 
 * @version 1.0.0
 */
@Service
public class NewsServiceImpl implements NewsService {

    /** お知らせの取得と登録 */
    private final NewsPublicationService component;
    /** お知らせの更新と削除 */
    private final NewsMaintenanceService maintenance;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param component
     *     お知らせの取得と登録
     * @param maintenance
     *     お知らせの更新と削除
     */
    NewsServiceImpl(NewsPublicationService component,
            NewsMaintenanceService maintenance) {
        this.component = component;
        this.maintenance = maintenance;
    }

    @Override
    public boolean deleteNews(Long id) throws BaseException {
        return maintenance.delete(id);
    }

    @Override
    public boolean updateNews(Long id, NewsEditApiRequest request) throws BaseException {
        return maintenance.edit(id, request.getTitle(), request.getDate(), request.getDetail());
    }

    @Override
    public void createNews(NewsEntryApiRequest request) throws BaseException {

        NewsDto dto = new NewsDto();
        BeanUtil.copy(request, dto);

        NewsDto.Tag tag = new NewsDto.Tag();
        BeanUtil.copy(request.getTag(), tag);
        dto.setTag(tag);

        // お知らせ情報の登録とJSONアップロード
        component.createNews(dto);
    }

    @Override
    public List<News> getNewsList(Pageable pageable) throws BaseException {

        SelectOption selectOption = new SelectOptionBuilder()
                .orderBy("SEQ_NEWS_INFO_ID", DESC)
                .pageable(pageable)
                .build();

        List<News> list = new ArrayList<>();

        // おしらせ情報 取得
        for (NewsInfo entity : component.findAll(selectOption)) {
            NewsListApiResponse.News news = new NewsListApiResponse.News();
            news.setSeqNewsInfoId(entity.getSeqNewsInfoId());
            news.setRegDate(entity.getRegDate());
            news.setUpdateDate(entity.getUpdateDate());

            // S3からお知らせJSONを取得
            NewsDto dto = component.getNewsDto(entity.getS3Key());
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

    @Override
    public PagingView getPagingView(Pageable pageable) {
        return PagingViewFactory.getPageView(pageable, "news?page", component.count());
    }

}
