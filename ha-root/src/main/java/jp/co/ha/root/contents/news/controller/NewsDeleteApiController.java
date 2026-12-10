package jp.co.ha.root.contents.news.controller;

import java.util.Optional;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.entity.NewsInfo;
import jp.co.ha.root.base.BaseRootApiController;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.news.request.NewsDeleteApiRequest;
import jp.co.ha.root.contents.news.response.NewsDeleteApiResponse;
import jp.co.ha.root.contents.news.service.NewsService;

/**
 * お知らせ情報削除APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class NewsDeleteApiController
        extends BaseRootApiController<NewsDeleteApiRequest, NewsDeleteApiResponse> {

    /** 対象のお知らせを削除し、管理操作を通知するサービス */
    private final NewsService service;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     一覧 API ごとの 1 ページあたりの表示件数を供給する設定
     * @param slack
     *     管理 API で発生した異常を Slack に通知するためのコンポーネント
     * @param service
     *     対象のお知らせを削除し、管理操作を通知するサービス
     */
    NewsDeleteApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack, NewsService service) {
        super(applicationProperties, slack);
        this.service = service;
    }

    /**
     * 削除
     *
     * @param seqNewsInfoId
     *     お知らせ情報ID
     * @param request
     *     おしらせ情報削除APIリクエスト
     * @return おしらせ情報削除APIレスポンス
     * @throws BaseException
     *     S3処理に失敗した場合
     */
    @DeleteMapping(value = "news/{seq_news_info_id}")
    public ResponseEntity<NewsDeleteApiResponse> delete(
            @PathVariable(name = "seq_news_info_id", required = true) Long seqNewsInfoId,
            NewsDeleteApiRequest request) throws BaseException {

        // お知らせ情報を検索
        Optional<NewsInfo> optional = service.getNews(seqNewsInfoId);
        if (!optional.isPresent()) {
            return ResponseEntity.badRequest()
                    .body(getErrorResponse("news_info is not found"));
        }

        // お知らせ情報を論理削除
        service.deleteNews(optional);

        // Slack通知
        service.noticeSlack(seqNewsInfoId);

        return ResponseEntity.ok(getSuccessResponse());
    }

    @Override
    protected NewsDeleteApiResponse getResponse() {
        return new NewsDeleteApiResponse();
    }

}
