package jp.co.ha.root.contents.api.controller;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.common.util.PagingViewFactory;
import jp.co.ha.common.validator.annotation.Decimal;
import jp.co.ha.root.base.BaseRootApiController;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.api.request.ApiLogListApiRequest;
import jp.co.ha.root.contents.api.response.ApiLogListApiResponse;
import jp.co.ha.root.contents.api.service.ApiLogListApiService;

/**
 * API通信ログ一覧取得APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class ApiLogListApiController
        extends BaseRootApiController<ApiLogListApiRequest, ApiLogListApiResponse> {

    /** 管理画面に返す API 通信ログとページ情報を取得するサービス */
    private final ApiLogListApiService apiLogListApiService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     一覧 API ごとの 1 ページあたりの表示件数を供給する設定
     * @param slack
     *     管理 API で発生した異常を Slack に通知するためのコンポーネント
     * @param apiLogListApiService
     *     管理画面に返す API 通信ログとページ情報を取得するサービス
     */
    public ApiLogListApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack, ApiLogListApiService apiLogListApiService) {
        super(applicationProperties, slack);
        this.apiLogListApiService = apiLogListApiService;
    }

    /**
     * 一覧取得
     *
     * @param request
     *     API通信ログ一覧取得APIリクエスト
     * @param page
     *     取得対象ページ
     * @return API通信ログ一覧取得APIレスポンス
     */
    @GetMapping(value = "apidata")
    public ResponseEntity<ApiLogListApiResponse> list(ApiLogListApiRequest request,
            @RequestParam(name = "page", required = true, defaultValue = "0") @Decimal(min = "0", message = "page is positive") Integer page) {

        // ページング情報を取得(1ページあたりの表示件数はapplication-${env}.ymlより取得)
        Pageable pageable = PagingViewFactory.getPageable(page,
                applicationProperties.apiPage());

        ApiLogListApiResponse response = getSuccessResponse();
        response.setApiLogList(apiLogListApiService.getApiLogList(pageable));
        response.setPaging(apiLogListApiService.getPagingView(pageable));

        return ResponseEntity.ok(response);
    }

    @Override
    protected ApiLogListApiResponse getResponse() {
        return new ApiLogListApiResponse();
    }
}
