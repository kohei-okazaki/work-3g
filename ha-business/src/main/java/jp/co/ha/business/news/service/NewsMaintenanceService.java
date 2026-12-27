package jp.co.ha.business.news.service;

import org.springframework.stereotype.Service;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.news.dto.NewsDto;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.entity.NewsInfo;

/**
 * 管理者によるお知らせの編集と削除。
 *
 * @version 1.0.0
 */
@Service
public class NewsMaintenanceService {

    /** 公開中のお知らせ */
    private final NewsPublicationService newsPublicationService;
    /** 削除通知 */
    private final SlackApiComponent slack;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param newsPublicationService
     *     公開中のお知らせ
     * @param slack
     *     削除通知
     */
    NewsMaintenanceService(NewsPublicationService newsPublicationService,
            SlackApiComponent slack) {
        this.newsPublicationService = newsPublicationService;
        this.slack = slack;
    }

    /**
     * 管理情報と本文を順に削除してから通知する。
     *
     * @param seqNewsInfoId
     *     お知らせ情報ID
     * @return 対象が存在して削除した場合は true
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    public boolean delete(Long seqNewsInfoId) throws BaseException {
        var current = newsPublicationService.findById(seqNewsInfoId);
        if (current.isEmpty()) {
            return false;
        }
        NewsInfo entity = current.get();
        newsPublicationService.updateLogicalDelete(entity);
        newsPublicationService.remove(entity.getS3Key());
        slack.send(ContentType.ROOT, "お知らせ情報ID=" + seqNewsInfoId + "を削除.");
        return true;
    }

    /**
     * 公開中のお知らせのキー、ID、タグを維持して本文を差し替える。
     *
     * @param seqNewsInfoId
     *     お知らせ情報ID
     * @param title
     *     題名
     * @param date
     *     掲載日
     * @param detail
     *     本文
     * @return 対象が存在して更新した場合は true
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    public boolean edit(Long seqNewsInfoId, String title, String date, String detail) throws BaseException {
        var current = newsPublicationService.findById(seqNewsInfoId);
        if (current.isEmpty()) {
            return false;
        }
        String key = current.get().getS3Key();
        NewsDto dto = newsPublicationService.getNewsDto(key);
        dto.setTitle(title);
        dto.setDate(date);
        dto.setDetail(detail);
        newsPublicationService.updateNews(dto, key);
        return true;
    }
}
