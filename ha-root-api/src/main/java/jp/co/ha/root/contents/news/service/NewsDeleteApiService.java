package jp.co.ha.root.contents.news.service;

import org.springframework.stereotype.Service;

import jp.co.ha.business.news.service.NewsMaintenanceService;
import jp.co.ha.common.exception.BaseException;

/**
 * お知らせ削除 API からの削除依頼の受付。
 *
 * @version 1.0.0
 */
@Service
public class NewsDeleteApiService {

    /** お知らせの削除 */
    private final NewsMaintenanceService newsMaintenanceService;

    /**
     * お知らせの削除を行う業務サービスを受け取る。
     *
     * @param newsMaintenanceService
     *     お知らせの削除
     */
    NewsDeleteApiService(NewsMaintenanceService newsMaintenanceService) {
        this.newsMaintenanceService = newsMaintenanceService;
    }

    /**
     * お知らせを削除する。
     *
     * @param seqNewsInfoId
     *     お知らせ情報ID
     * @return 削除した場合は true
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    public boolean deleteNews(Long seqNewsInfoId) throws BaseException {
        return newsMaintenanceService.delete(seqNewsInfoId);
    }
}
