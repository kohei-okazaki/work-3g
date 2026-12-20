package jp.co.ha.root.contents.tools.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.root.base.BaseRootApiController;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.tools.request.RoleMtListApiRequest;
import jp.co.ha.root.contents.tools.response.RoleMtListApiResponse;
import jp.co.ha.root.contents.tools.service.RoleMtListApiService;

/**
 * 権限マスタリスト取得APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class RoleMtListApiController
        extends BaseRootApiController<RoleMtListApiRequest, RoleMtListApiResponse> {

    /** 選択肢の取得 */
    private final RoleMtListApiService roleMtListApiService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     管理 API の設定
     * @param slack
     *     共通エラー通知
     * @param roleMtListApiService
     *     選択肢の取得
     */
    public RoleMtListApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack,
            RoleMtListApiService roleMtListApiService) {
        super(applicationProperties, slack);
        this.roleMtListApiService = roleMtListApiService;
    }

    /**
     * 権限マスタリスト取得
     *
     * @param request
     *     権限マスタリスト取得APIリクエスト
     * @return 権限マスタリスト取得APIレスポンス
     */
    @GetMapping(value = "roles")
    public ResponseEntity<RoleMtListApiResponse> get(RoleMtListApiRequest request) {
        RoleMtListApiResponse response = getSuccessResponse();
        roleMtListApiService.roles(response);
        return ResponseEntity.ok(response);
    }

    @Override
    protected RoleMtListApiResponse getResponse() {
        return new RoleMtListApiResponse();
    }
}
