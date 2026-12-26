package jp.co.ha.root.contents.user.controller;

import java.security.Principal;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.component.UserWriteTransaction.WriteFailure;
import jp.co.ha.business.user.exception.InvalidRootUserInput;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.root.base.BaseRootApiController;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.user.request.UserEditApiRequest;
import jp.co.ha.root.contents.user.response.UserEditApiResponse;
import jp.co.ha.root.contents.user.service.RootUserEditApiService;

/**
 * ユーザ編集APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class RootUserEditApiController
        extends BaseRootApiController<UserEditApiRequest, UserEditApiResponse> {

    /** 管理者の編集処理中に発生したエラーを記録するロガー */
    private static final Logger logger = LoggerFactory
            .getLogger(RootUserEditApiController.class);

    /** 管理者の登録・更新 */
    private final RootUserEditApiService rootUserEditApiService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     管理 API の設定
     * @param slack
     *     共通エラー通知
     * @param rootUserEditApiService
     *     管理者の登録・更新
     */
    public RootUserEditApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack,
            RootUserEditApiService rootUserEditApiService) {
        super(applicationProperties, slack);
        this.rootUserEditApiService = rootUserEditApiService;
    }

    /**
     * 編集対象を検索し、権限とログイン情報の変更を一括で確定する。
     *
     * @param seqLoginId
     *     管理者サイトユーザログイン情報ID
     * @param request
     *     ユーザ編集APIリクエスト
     * @param principal
     *     セッションで認証した操作主体
     * @return ユーザ編集APIレスポンス
     */
    @PreAuthorize("#p0.toString() == authentication.name and @rootAccess.canSetRoles(authentication, #p1.roles)")
    @PutMapping(value = "user/{seq_login_id}", produces = {
            MediaType.APPLICATION_JSON_VALUE })
    public ResponseEntity<UserEditApiResponse> edit(
            @PathVariable(name = "seq_login_id", required = true) Long seqLoginId,
            @Valid @RequestBody UserEditApiRequest request, Principal principal) {
        if (request.getPassword() != null && !request.getPassword().isEmpty()
                && (principal == null || !seqLoginId.toString().equals(principal.getName()))) {
            return ResponseEntity.badRequest().body(getErrorResponse("password change requires own account"));
        }
        try {
            rootUserEditApiService.edit(seqLoginId, request);
        } catch (InvalidRootUserInput e) {
            return ResponseEntity.badRequest().body(getErrorResponse(e.getMessage()));
        } catch (WriteFailure e) {
            logger.error("データの更新に失敗しました", e.getCause());
            slack.sendError(ContentType.ROOT, e.getCause());
            return ResponseEntity.badRequest()
                    .body(getErrorResponse("data update error"));
        }
        return ResponseEntity.ok(getSuccessResponse());
    }

    @Override
    protected UserEditApiResponse getResponse() {
        return new UserEditApiResponse();
    }

}
