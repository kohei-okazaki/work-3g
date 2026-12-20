package jp.co.ha.root.contents.news.controller;

import jakarta.validation.Valid;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.root.base.BaseRootApiController;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.news.request.NewsEditApiRequest;
import jp.co.ha.root.contents.news.response.NewsEditApiResponse;
import jp.co.ha.root.contents.news.service.NewsEditApiService;

/**
 * お知らせ情報編集APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class NewsEditApiController
        extends BaseRootApiController<NewsEditApiRequest, NewsEditApiResponse> {

    /** 編集対象のお知らせを確認し、変更を反映するサービス */
    private final NewsEditApiService newsEditApiService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     一覧 API ごとの 1 ページあたりの表示件数を供給する設定
     * @param slack
     *     管理 API で発生した異常を Slack に通知するためのコンポーネント
     * @param newsEditApiService
     *     編集対象のお知らせを確認し、変更を反映するサービス
     */
    NewsEditApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack, NewsEditApiService newsEditApiService) {
        super(applicationProperties, slack);
        this.newsEditApiService = newsEditApiService;
    }

    /**
     * 編集
     *
     * @param seqNewsInfoId
     *     お知らせ情報ID
     * @param request
     *     おしらせ情報編集APIリクエスト
     * @return おしらせ情報編集APIレスポンス
     * @throws BaseException
     *     JSONの取得/アップロードまたはSlackの通知に失敗した場合
     */
    @PutMapping(value = "news/{seq_news_info_id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<NewsEditApiResponse> edit(
            @PathVariable(name = "seq_news_info_id", required = true) Long seqNewsInfoId,
            @Valid @RequestBody NewsEditApiRequest request) throws BaseException {

        if (!newsEditApiService.updateNews(seqNewsInfoId, request)) {
            return ResponseEntity.badRequest()
                    .body(getErrorResponse("news_info is not found"));
        }
        return ResponseEntity.ok(getSuccessResponse());
    }

    @Override
    protected NewsEditApiResponse getResponse() {
        return new NewsEditApiResponse();
    }

}
