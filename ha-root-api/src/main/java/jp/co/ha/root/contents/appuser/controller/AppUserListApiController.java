package jp.co.ha.root.contents.appuser.controller;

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
import jp.co.ha.root.contents.appuser.request.AppUserListApiRequest;
import jp.co.ha.root.contents.appuser.response.AppUserListApiResponse;
import jp.co.ha.root.contents.appuser.service.AppUserListApiService;

/**
 * ユーザ情報一覧取得APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class AppUserListApiController
        extends BaseRootApiController<AppUserListApiRequest, AppUserListApiResponse> {

    /** 管理画面に表示するアプリ利用者の一覧とページ情報を供給するサービス */
    private final AppUserListApiService appUserListApiService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     一覧 API ごとの 1 ページあたりの表示件数を供給する設定
     * @param slack
     *     管理 API で発生した異常を Slack に通知するためのコンポーネント
     * @param appUserListApiService
     *     管理画面に表示するアプリ利用者の一覧とページ情報を供給するサービス
     */
    public AppUserListApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack, AppUserListApiService appUserListApiService) {
        super(applicationProperties, slack);
        this.appUserListApiService = appUserListApiService;
    }

    /**
     * ユーザ情報一覧取得
     *
     * @param request
     *     ユーザ情報一覧取得APIリクエスト
     * @param page
     *     取得対象ページ
     * @return ユーザ情報一覧取得APIレスポンス
     */
    @GetMapping(value = "account")
    public ResponseEntity<AppUserListApiResponse> list(AppUserListApiRequest request,
            @RequestParam(name = "page", defaultValue = "0") @Decimal(min = "0", message = "page is positive") Integer page) {

        // ページング情報を取得(1ページあたりの表示件数はapplication-${env}.ymlより取得)
        Pageable pageable = PagingViewFactory.getPageable(page,
                applicationProperties.accountPage());

        AppUserListApiResponse response = getSuccessResponse();
        response.setAccountResponseList(appUserListApiService.getDashboardUsers(pageable));
        response.setPaging(appUserListApiService.getPagingView(pageable));

        return ResponseEntity.ok(response);
    }

    @Override
    protected AppUserListApiResponse getResponse() {
        return new AppUserListApiResponse();
    }

}
