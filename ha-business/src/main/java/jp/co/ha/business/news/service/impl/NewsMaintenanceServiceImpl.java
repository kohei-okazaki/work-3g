package jp.co.ha.business.news.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.news.dto.NewsDto;
import jp.co.ha.business.news.service.NewsMaintenanceService;
import jp.co.ha.business.news.service.NewsPublicationService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.entity.NewsInfo;

/**
 * 管理者によるお知らせの編集と削除の実装。
 *
 * @version 1.0.0
 */
@Service
public class NewsMaintenanceServiceImpl implements NewsMaintenanceService {

    /** 公開中のお知らせ */
    private final NewsPublicationService publication;
    /** 削除通知 */
    private final SlackApiComponent slack;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param publication
     *     公開中のお知らせ
     * @param slack
     *     削除通知
     */
    NewsMaintenanceServiceImpl(NewsPublicationService publication,
            SlackApiComponent slack) {
        this.publication = publication;
        this.slack = slack;
    }

    @Override
    public boolean delete(Long id) throws BaseException {
        var current = publication.findById(id);
        if (current.isEmpty()) {
            return false;
        }
        NewsInfo entity = current.get();
        publication.updateLogicalDelete(entity);
        publication.remove(entity.getS3Key());
        slack.send(ContentType.ROOT, "お知らせ情報ID=" + id + "を削除.");
        return true;
    }

    @Override
    public boolean edit(Long id, String title, String date, String detail) throws BaseException {
        var current = publication.findById(id);
        if (current.isEmpty()) {
            return false;
        }
        String key = current.get().getS3Key();
        NewsDto dto = publication.getNewsDto(key);
        dto.setTitle(title);
        dto.setDate(date);
        dto.setDetail(detail);
        publication.updateNews(dto, key);
        return true;
    }
}
