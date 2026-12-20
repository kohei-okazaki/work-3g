package jp.co.ha.root.contents.tools.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.root.base.BaseRootApiController;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.tools.request.RoleMtListApiRequest;
import jp.co.ha.root.contents.tools.response.RoleMtListApiResponse;
import jp.co.ha.root.contents.tools.service.MasterService;

/**
 * 権限マスタリスト取得APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class RoleMtListApiController
        extends BaseRootApiController<RoleMtListApiRequest, RoleMtListApiResponse> {

    /** 選択肢の取得 */
    private final MasterService service;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     管理 API の設定
     * @param slack
     *     共通エラー通知
     * @param service
     *     選択肢の取得
     */
    public RoleMtListApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack,
            MasterService service) {
        super(applicationProperties, slack);
        this.service = service;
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
        service.roles(response);
        return ResponseEntity.ok(response);
    }

    @Override
    protected RoleMtListApiResponse getResponse() {
        return new RoleMtListApiResponse();
    }
}
