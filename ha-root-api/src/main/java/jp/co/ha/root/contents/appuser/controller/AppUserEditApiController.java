package jp.co.ha.root.contents.appuser.controller;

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
import jp.co.ha.root.contents.appuser.request.AppUserEditApiRequest;
import jp.co.ha.root.contents.appuser.response.AppUserEditApiResponse;
import jp.co.ha.root.contents.appuser.service.AppUserEditApiService;

/**
 * ユーザ情報編集APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class AppUserEditApiController
        extends BaseRootApiController<AppUserEditApiRequest, AppUserEditApiResponse> {

    /** 利用者編集 */
    private final AppUserEditApiService appUserEditApiService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     管理 API の設定
     * @param slack
     *     共通エラー通知
     * @param appUserEditApiService
     *     利用者編集
     */
    public AppUserEditApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack,
            AppUserEditApiService appUserEditApiService) {
        super(applicationProperties, slack);
        this.appUserEditApiService = appUserEditApiService;
    }

    /**
     * ユーザ情報編集処理
     *
     * @param seqUserId
     *     ユーザID
     * @param request
     *     ユーザ情報編集APIリクエスト
     * @return ユーザ情報編集APIレスポンス
     * @throws BaseException
     *     ユーザ情報の編集に失敗した場合
     */
    @PutMapping(value = "account/{seq_user_id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AppUserEditApiResponse> edit(
            @PathVariable(name = "seq_user_id", required = true) Long seqUserId,
            @Valid @RequestBody AppUserEditApiRequest request) throws BaseException {
        if (!appUserEditApiService.edit(seqUserId, request)) {
            return ResponseEntity.badRequest().body(getErrorResponse("user is not found"));
        }
        return ResponseEntity.ok(getSuccessResponse());
    }

    @Override
    protected AppUserEditApiResponse getResponse() {
        return new AppUserEditApiResponse();
    }

}
