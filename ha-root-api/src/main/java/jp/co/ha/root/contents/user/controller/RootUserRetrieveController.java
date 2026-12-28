package jp.co.ha.root.contents.user.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.root.base.BaseRootApiController;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.user.request.UserRetrieveApiRequest;
import jp.co.ha.root.contents.user.response.UserRetrieveApiResponse;
import jp.co.ha.root.contents.user.service.RootUserRetrieveService;

/**
 * ユーザ取得APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class RootUserRetrieveController
        extends BaseRootApiController<UserRetrieveApiRequest, UserRetrieveApiResponse> {

    /** 管理者照会 */
    private final RootUserRetrieveService rootUserRetrieveService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     管理 API の設定
     * @param slack
     *     共通エラー通知
     * @param rootUserRetrieveService
     *     管理者照会
     */
    RootUserRetrieveController(ApplicationProperties applicationProperties,
            SlackApiComponent slack,
            RootUserRetrieveService rootUserRetrieveService) {
        super(applicationProperties, slack);
        this.rootUserRetrieveService = rootUserRetrieveService;
    }

    /**
     * ユーザ取得処理
     *
     * @param request
     *     ユーザ情報取得APIリクエスト
     * @param seqLoginId
     *     管理者サイトユーザログイン情報ID
     * @return ユーザ情報取得APIレスポンス
     */
    @PreAuthorize("#p1.toString() == authentication.name")
    @GetMapping(value = "user/{seq_login_id}")
    public ResponseEntity<UserRetrieveApiResponse> retrieve(
            UserRetrieveApiRequest request,
            @PathVariable(name = "seq_login_id", required = true) Long seqLoginId) {
        UserRetrieveApiResponse response = getSuccessResponse();
        if (!rootUserRetrieveService.populate(seqLoginId, response)) {
            return ResponseEntity.badRequest().body(getErrorResponse("user data is not found"));
        }
        return ResponseEntity.ok(response);
    }

    @Override
    protected UserRetrieveApiResponse getResponse() {
        return new UserRetrieveApiResponse();
    }
}
