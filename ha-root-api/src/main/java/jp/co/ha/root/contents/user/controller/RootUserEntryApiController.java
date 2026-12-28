package jp.co.ha.root.contents.user.controller;

import jakarta.validation.Valid;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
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
import jp.co.ha.root.contents.user.request.UserEntryApiRequest;
import jp.co.ha.root.contents.user.response.UserEntryApiResponse;
import jp.co.ha.root.contents.user.service.RootUserEntryApiService;

/**
 * ユーザ登録APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class RootUserEntryApiController
        extends BaseRootApiController<UserEntryApiRequest, UserEntryApiResponse> {

    /** 管理者の登録処理中に発生したエラーを記録するロガー */
    private static final Logger logger = LoggerFactory
            .getLogger(RootUserEntryApiController.class);

    /** 管理者の登録・更新 */
    private final RootUserEntryApiService rootUserEntryApiService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     管理 API の設定
     * @param slack
     *     共通エラー通知
     * @param rootUserEntryApiService
     *     管理者の登録・更新
     */
    public RootUserEntryApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack, RootUserEntryApiService rootUserEntryApiService) {
        super(applicationProperties, slack);
        this.rootUserEntryApiService = rootUserEntryApiService;
    }

    /**
     * 管理者を登録し、書き込みの確定後に採番した管理者サイトユーザログイン情報IDを返す。
     *
     * @param request
     *     ユーザ登録APIリクエスト
     * @return ユーザ登録APIレスポンス
     */
    @PostMapping(value = "user", produces = { MediaType.APPLICATION_JSON_VALUE })
    public ResponseEntity<UserEntryApiResponse> entry(
            @Valid @RequestBody UserEntryApiRequest request) {
        Long seqLoginId;
        try {
            seqLoginId = rootUserEntryApiService.entry(request);
        } catch (InvalidRootUserInput e) {
            return ResponseEntity.badRequest().body(getErrorResponse(e.getMessage()));
        } catch (WriteFailure e) {
            logger.error("データの登録に失敗しました", e.getCause());
            slack.sendError(ContentType.ROOT, e.getCause());
            return ResponseEntity.badRequest()
                    .body(getErrorResponse("data regist error"));
        }

        UserEntryApiResponse response = getSuccessResponse();
        response.setSeqLoginId(seqLoginId);
        return ResponseEntity.ok(response);
    }

    @Override
    protected UserEntryApiResponse getResponse() {
        return new UserEntryApiResponse();
    }

}
