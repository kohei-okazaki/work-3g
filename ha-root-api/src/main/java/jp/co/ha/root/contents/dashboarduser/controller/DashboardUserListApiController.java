package jp.co.ha.root.contents.dashboarduser.controller;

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
import jp.co.ha.root.contents.dashboarduser.request.DashboardUserListApiRequest;
import jp.co.ha.root.contents.dashboarduser.response.DashboardUserListApiResponse;
import jp.co.ha.root.contents.dashboarduser.service.DashboardUserListApiService;

/**
 * 一般利用者情報一覧取得APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class DashboardUserListApiController
        extends BaseRootApiController<DashboardUserListApiRequest, DashboardUserListApiResponse> {

    /** 管理画面に表示する一般利用者の一覧とページ情報を供給するサービス */
    private final DashboardUserListApiService dashboardUserListApiService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     一覧 API ごとの 1 ページあたりの表示件数を供給する設定
     * @param slack
     *     管理 API で発生した異常を Slack に通知するためのコンポーネント
     * @param dashboardUserListApiService
     *     管理画面に表示する一般利用者の一覧とページ情報を供給するサービス
     */
    public DashboardUserListApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack,
            DashboardUserListApiService dashboardUserListApiService) {
        super(applicationProperties, slack);
        this.dashboardUserListApiService = dashboardUserListApiService;
    }

    /**
     * 一般利用者情報一覧取得
     *
     * @param request
     *     一般利用者情報一覧取得APIリクエスト
     * @param page
     *     取得対象ページ
     * @return 一般利用者情報一覧取得APIレスポンス
     */
    @GetMapping(value = "dashboard_user")
    public ResponseEntity<DashboardUserListApiResponse> list(DashboardUserListApiRequest request,
            @RequestParam(name = "page", defaultValue = "0") @Decimal(min = "0", message = "page is positive") Integer page) {

        // ページング情報を取得(1ページあたりの表示件数はapplication-${env}.ymlより取得)
        Pageable pageable = PagingViewFactory.getPageable(page,
                applicationProperties.dashboardUserPage());

        DashboardUserListApiResponse response = getSuccessResponse();
        response.setDashboardUserResponseList(dashboardUserListApiService.getDashboardUsers(pageable));
        response.setPaging(dashboardUserListApiService.getPagingView(pageable));

        return ResponseEntity.ok(response);
    }

    @Override
    protected DashboardUserListApiResponse getResponse() {
        return new DashboardUserListApiResponse();
    }

}
