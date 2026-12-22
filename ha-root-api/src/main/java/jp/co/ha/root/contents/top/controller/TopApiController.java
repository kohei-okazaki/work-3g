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

/**
 * Top情報取得APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class TopApiController
        extends BaseRootApiController<TopApiRequest, TopApiResponse> {

    /** 登録件数のグラフ用パラメーターの検証結果を記録するロガー */
    private static final Logger LOG = LoggerFactory.getLogger(TopApiController.class);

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
        return graphs(date, true, true);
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
        return graphs(date, false, true);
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
        return graphs(date, true, false);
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
     * @param includeDashboardUserRegistrations
     *     一般利用者の登録件数を含めるか
     * @param includeHealthInfoRegistrations
     *     健康情報を含めるか
     * @return グラフまたは入力エラー
     */
    private ResponseEntity<TopApiResponse> graphs(String date, boolean includeDashboardUserRegistrations,
            boolean includeHealthInfoRegistrations) {
        TopApiResponse response = getSuccessResponse();
        try {
            topApiService.populate(date, includeDashboardUserRegistrations, includeHealthInfoRegistrations, response);
            return ResponseEntity.ok(response);
        } catch (DateTimeException e) {
            LOG.warn("date parse error", e);
            slack.sendError(ContentType.ROOT, e);
            return ResponseEntity.badRequest().body(
                    getErrorResponse("date format error. date is yyyymm"));
        }
    }
}
