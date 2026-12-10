package jp.co.ha.root.contents.tools.controller;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.db.crud.read.RootRoleMtSearchService;
import jp.co.ha.db.entity.RootRoleMt;
import jp.co.ha.root.base.BaseRootApiController;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.tools.request.RoleMtListApiRequest;
import jp.co.ha.root.contents.tools.response.RoleMtListApiResponse;

/**
 * 権限マスタリスト取得APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class RoleMtListApiController
        extends BaseRootApiController<RoleMtListApiRequest, RoleMtListApiResponse> {

    /** 管理者の登録・編集時に選択できる権限区分を取得するサービス */
    private final RootRoleMtSearchService rootRoleMtSearchService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     一覧 API ごとの 1 ページあたりの表示件数を供給する設定
     * @param slack
     *     管理 API で発生した異常を Slack に通知するためのコンポーネント
     * @param rootRoleMtSearchService
     *     管理者の登録・編集時に選択できる権限区分を取得するサービス
     */
    public RoleMtListApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack, RootRoleMtSearchService rootRoleMtSearchService) {
        super(applicationProperties, slack);
        this.rootRoleMtSearchService = rootRoleMtSearchService;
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

        List<RootRoleMt> roleList = rootRoleMtSearchService.findAll();
        RoleMtListApiResponse response = getSuccessResponse();
        response.setRoles(roleList.stream().map(e -> {
            RoleMtListApiResponse.Role role = new RoleMtListApiResponse.Role();
            role.setValue(e.getRole());
            role.setLabel(e.getRoleName());
            return role;
        }).collect(Collectors.toList()));

        return ResponseEntity.ok(response);
    }

    @Override
    protected RoleMtListApiResponse getResponse() {
        return new RoleMtListApiResponse();
    }
}
