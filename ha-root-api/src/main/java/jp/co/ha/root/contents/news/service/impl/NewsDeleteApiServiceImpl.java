package jp.co.ha.root.contents.news.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.news.service.NewsMaintenanceService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.root.contents.news.service.NewsDeleteApiService;

/**
 * お知らせ削除 API からの削除依頼の受付の実装。
 *
 * @version 1.0.0
 */
@Service
public class NewsDeleteApiServiceImpl implements NewsDeleteApiService {

    /** お知らせの削除 */
    private final NewsMaintenanceService newsMaintenanceService;

    /**
     * お知らせの削除を行う業務サービスを受け取る。
     *
     * @param newsMaintenanceService
     *     お知らせの削除
     */
    NewsDeleteApiServiceImpl(NewsMaintenanceService newsMaintenanceService) {
        this.newsMaintenanceService = newsMaintenanceService;
    }

    @Override
    public boolean deleteNews(Long seqNewsInfoId) throws BaseException {
        return newsMaintenanceService.delete(seqNewsInfoId);
    }
}
