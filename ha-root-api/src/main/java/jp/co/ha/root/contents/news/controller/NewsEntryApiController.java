package jp.co.ha.root.contents.news.controller;

import jakarta.validation.Valid;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.root.base.BaseRootApiController;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.news.request.NewsEntryApiRequest;
import jp.co.ha.root.contents.news.response.NewsEntryApiResponse;
import jp.co.ha.root.contents.news.service.NewsEntryApiService;

/**
 * お知らせ情報登録APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class NewsEntryApiController
        extends BaseRootApiController<NewsEntryApiRequest, NewsEntryApiResponse> {

    /** 管理画面で入力されたお知らせを新規登録するサービス */
    private final NewsEntryApiService newsEntryApiService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     一覧 API ごとの 1 ページあたりの表示件数を供給する設定
     * @param slack
     *     管理 API で発生した異常を Slack に通知するためのコンポーネント
     * @param newsEntryApiService
     *     管理画面で入力されたお知らせを新規登録するサービス
     */
    NewsEntryApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack, NewsEntryApiService newsEntryApiService) {
        super(applicationProperties, slack);
        this.newsEntryApiService = newsEntryApiService;
    }

    /**
     * 登録
     *
     * @param request
     *     お知らせ情報登録APIリクエスト
     * @return お知らせ情報登録APIレスポンス
     * @throws BaseException
     *     JSONの取得/アップロードまたはSlackの通知に失敗した場合
     */
    @PostMapping(value = "news", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<NewsEntryApiResponse> entry(
            @Valid @RequestBody NewsEntryApiRequest request) throws BaseException {

        newsEntryApiService.createNews(request);

        return ResponseEntity.ok(getSuccessResponse());
    }

    @Override
    protected NewsEntryApiResponse getResponse() {
        return new NewsEntryApiResponse();
    }

}
