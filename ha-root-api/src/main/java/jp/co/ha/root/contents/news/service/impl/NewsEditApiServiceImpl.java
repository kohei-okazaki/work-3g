package jp.co.ha.root.contents.news.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.news.service.NewsMaintenanceService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.root.contents.news.request.NewsEditApiRequest;
import jp.co.ha.root.contents.news.service.NewsEditApiService;

/**
 * お知らせ編集リクエストの変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class NewsEditApiServiceImpl implements NewsEditApiService {

    /** お知らせの編集 */
    private final NewsMaintenanceService newsMaintenanceService;

    /**
     * お知らせの編集を行う業務サービスを受け取る。
     *
     * @param newsMaintenanceService
     *     お知らせの編集
     */
    NewsEditApiServiceImpl(NewsMaintenanceService newsMaintenanceService) {
        this.newsMaintenanceService = newsMaintenanceService;
    }

    @Override
    public boolean updateNews(Long seqNewsInfoId, NewsEditApiRequest request) throws BaseException {
        return newsMaintenanceService.edit(seqNewsInfoId, request.getTitle(), request.getDate(), request.getDetail());
    }
}
