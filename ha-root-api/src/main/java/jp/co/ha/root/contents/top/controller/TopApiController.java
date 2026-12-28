package jp.co.ha.root.contents.top.controller;

import java.time.DateTimeException;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.root.base.BaseRootApiController;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.top.request.TopApiRequest;
import jp.co.ha.root.contents.top.response.TopApiResponse;
import jp.co.ha.root.contents.top.service.TopApiService;
import jp.co.ha.root.contents.top.service.TopApiService.Graph;

/**
 * 運用概要の指標、日別グラフと最新履歴の取得を受け付ける。
 *
 * @version 1.0.0
 */
@RestController
public class TopApiController
        extends BaseRootApiController<TopApiRequest, TopApiResponse> {

    /** 登録件数のグラフ用パラメーターの検証結果を記録するロガー */
    private static final Logger logger = LoggerFactory.getLogger(TopApiController.class);

    /** 集計結果の取得 */
    private final TopApiService topApiService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     管理 API の設定
     * @param slack
     *     共通エラー通知
     * @param topApiService
     *     集計結果の取得
     */
    TopApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack,
            TopApiService topApiService) {
        super(applicationProperties, slack);
        this.topApiService = topApiService;
    }

    /**
     * Top情報取得
     *
     * @param request
     *     Top情報取得APIリクエスト
     * @param date
     *     対象年月
     * @return Top情報取得APIレスポンス
     */
    @GetMapping(value = "top")
    public ResponseEntity<TopApiResponse> top(TopApiRequest request,
            @RequestParam(name = "date", required = false) String date) {
        return graphs(date, Graph.REGISTRATIONS);
    }

    /**
     * Top情報(健康情報)取得
     *
     * @param request
     *     Top情報取得APIリクエスト
     * @param date
     *     対象年月
     * @return Top情報取得APIレスポンス
     */
    @GetMapping(value = "top/healthinfo")
    public ResponseEntity<TopApiResponse> healthinfo(TopApiRequest request,
            @RequestParam(name = "date", required = false) String date) {
        return graphs(date, Graph.HEALTH_INFO);
    }

    /**
     * Top情報(一般利用者情報)取得
     *
     * @param request
     *     Top情報取得APIリクエスト
     * @param date
     *     対象年月
     * @return Top情報取得APIレスポンス
     */
    @GetMapping(value = "top/dashboard_user")
    public ResponseEntity<TopApiResponse> dashboardUserRegistrations(TopApiRequest request,
            @RequestParam(name = "date", required = false) String date) {
        return graphs(date, Graph.DASHBOARD_USER);
    }

    /**
     * 対象月の日別 API 通信件数を取得する。
     *
     * @param request
     *     運用概要のリクエスト
     * @param date
     *     対象年月
     * @return 日別の通信件数または入力エラー
     */
    @GetMapping("top/apidata")
    public ResponseEntity<TopApiResponse> apiRequests(TopApiRequest request,
            @RequestParam(name = "date", required = false) String date) {
        return graphs(date, Graph.API_LOG);
    }

    /**
     * 一般利用者総数と本日の件数を取得する。
     *
     * @param request
     *     運用概要のリクエスト
     * @return 集計した4指標
     */
    @GetMapping("top/summary")
    public ResponseEntity<TopApiResponse> summary(TopApiRequest request) {
        var response = getSuccessResponse();
        topApiService.populateSummary(response);
        return ResponseEntity.ok(response);
    }

    /**
     * 各一覧の最新5件までをまとめて取得する。
     *
     * @param request
     *     運用概要のリクエスト
     * @return 問い合わせ、ジョブ実行、API エラーの概要
     */
    @GetMapping("top/recent")
    public ResponseEntity<TopApiResponse> recent(TopApiRequest request) {
        var response = getSuccessResponse();
        topApiService.populateRecent(response);
        return ResponseEntity.ok(response);
    }

    @Override
    protected TopApiResponse getResponse() {
        return new TopApiResponse();
    }

    /**
     * 対象年月の入力エラーを共通の応答に変換する。
     *
     * @param date
     *     対象年月
     * @param graph
     *     取得する系列
     * @return グラフまたは入力エラー
     */
    private ResponseEntity<TopApiResponse> graphs(String date, Graph graph) {
        TopApiResponse response = getSuccessResponse();
        try {
            topApiService.populate(date, graph, response);
            return ResponseEntity.ok(response);
        } catch (DateTimeException e) {
            logger.warn("date parse error", e);
            slack.sendError(ContentType.ROOT, e);
            return ResponseEntity.badRequest().body(
                    getErrorResponse("date format error. date is yyyymm"));
        }
    }
}
