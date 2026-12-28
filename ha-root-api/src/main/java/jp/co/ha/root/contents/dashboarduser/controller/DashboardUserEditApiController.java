package jp.co.ha.root.contents.dashboarduser.controller;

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
import jp.co.ha.root.contents.dashboarduser.request.DashboardUserEditApiRequest;
import jp.co.ha.root.contents.dashboarduser.response.DashboardUserEditApiResponse;
import jp.co.ha.root.contents.dashboarduser.service.DashboardUserEditApiService;

/**
 * 一般利用者情報編集APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class DashboardUserEditApiController
        extends BaseRootApiController<DashboardUserEditApiRequest, DashboardUserEditApiResponse> {

    /** 利用者編集 */
    private final DashboardUserEditApiService dashboardUserEditApiService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     管理 API の設定
     * @param slack
     *     共通エラー通知
     * @param dashboardUserEditApiService
     *     利用者編集
     */
    public DashboardUserEditApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack,
            DashboardUserEditApiService dashboardUserEditApiService) {
        super(applicationProperties, slack);
        this.dashboardUserEditApiService = dashboardUserEditApiService;
    }

    /**
     * 一般利用者情報編集処理
     *
     * @param seqUserId
     *     一般利用者ID
     * @param request
     *     一般利用者情報編集APIリクエスト
     * @return 一般利用者情報編集APIレスポンス
     * @throws BaseException
     *     一般利用者情報の編集に失敗した場合
     */
    @PutMapping(value = "dashboard_user/{seq_user_id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<DashboardUserEditApiResponse> edit(
            @PathVariable(name = "seq_user_id", required = true) Long seqUserId,
            @Valid @RequestBody DashboardUserEditApiRequest request) throws BaseException {
        if (!dashboardUserEditApiService.edit(seqUserId, request)) {
            return ResponseEntity.badRequest().body(getErrorResponse("user is not found"));
        }
        return ResponseEntity.ok(getSuccessResponse());
    }

    @Override
    protected DashboardUserEditApiResponse getResponse() {
        return new DashboardUserEditApiResponse();
    }

}
