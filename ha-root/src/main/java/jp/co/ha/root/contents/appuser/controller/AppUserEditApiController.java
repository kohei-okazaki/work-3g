package jp.co.ha.root.contents.appuser.controller;

import jakarta.validation.Valid;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.component.UserComponent;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.db.entity.User;
import jp.co.ha.root.base.BaseRootApiController;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.appuser.request.AppUserEditApiRequest;
import jp.co.ha.root.contents.appuser.response.AppUserEditApiResponse;

/**
 * ユーザ情報編集APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class AppUserEditApiController
        extends BaseRootApiController<AppUserEditApiRequest, AppUserEditApiResponse> {

    /** 編集対象の利用者を確認し、変更内容を保存するコンポーネント */
    private final UserComponent userComponent;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     一覧 API ごとの 1 ページあたりの表示件数を供給する設定
     * @param slack
     *     管理 API で発生した異常を Slack に通知するためのコンポーネント
     * @param userComponent
     *     編集対象の利用者を確認し、変更内容を保存するコンポーネント
     */
    public AppUserEditApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack, UserComponent userComponent) {
        super(applicationProperties, slack);
        this.userComponent = userComponent;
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

        if (!userComponent.findById(seqUserId).isPresent()) {
            // 指定したユーザIDのuserが存在しない場合
            return ResponseEntity.badRequest()
                    .body(getErrorResponse("user is not found"));
        }

        User entity = new User();
        BeanUtil.copy(request, entity);
        entity.setSeqUserId(seqUserId);
        userComponent.updateUserById(entity);

        return ResponseEntity.ok(getSuccessResponse());
    }

    @Override
    protected AppUserEditApiResponse getResponse() {
        return new AppUserEditApiResponse();
    }

}
