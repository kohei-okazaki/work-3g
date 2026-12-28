package jp.co.ha.root.contents.news.service;

import org.springframework.stereotype.Service;

import jp.co.ha.business.news.service.NewsMaintenanceService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.root.contents.news.request.NewsEditApiRequest;

/**
 * お知らせ編集リクエストの変換。
 *
 * @version 1.0.0
 */
@Service
public class NewsEditApiService {

    /** お知らせの編集 */
    private final NewsMaintenanceService newsMaintenanceService;

    /**
     * お知らせの編集を行う業務サービスを受け取る。
     *
     * @param newsMaintenanceService
     *     お知らせの編集
     */
    NewsEditApiService(NewsMaintenanceService newsMaintenanceService) {
        this.newsMaintenanceService = newsMaintenanceService;
    }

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
    public boolean updateNews(Long seqNewsInfoId, NewsEditApiRequest request) throws BaseException {
        return newsMaintenanceService.edit(seqNewsInfoId, request.getTitle(), request.getDate(), request.getDetail());
    }
}
