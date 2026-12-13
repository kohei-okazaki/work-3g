package jp.co.ha.root.contents.user.controller;

import java.util.List;
import java.util.stream.Collectors;

import jakarta.validation.Valid;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.component.UserWriteTransaction;
import jp.co.ha.business.component.UserWriteTransaction.WriteFailure;
import jp.co.ha.business.config.PasswordConfig;
import jp.co.ha.business.db.crud.create.RootUserRoleDetailMtCreateService;
import jp.co.ha.business.db.crud.delete.RootUserRoleDetailMtDeleteService;
import jp.co.ha.business.db.crud.read.RootLoginInfoSearchService;
import jp.co.ha.business.db.crud.read.RootRoleMtSearchService;
import jp.co.ha.business.db.crud.update.RootLoginInfoUpdateService;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.type.CommonFlag;
import jp.co.ha.common.util.CollectionUtil;
import jp.co.ha.common.util.StringUtil;
import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.db.entity.RootRoleMt;
import jp.co.ha.db.entity.RootUserRoleDetailMt;
import jp.co.ha.db.entity.custom.CompositeRootUserInfo;
import jp.co.ha.root.base.BaseRootApiController;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.user.request.UserEditApiRequest;
import jp.co.ha.root.contents.user.response.UserEditApiResponse;

/**
 * ユーザ編集APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class UserEditApiController
        extends BaseRootApiController<UserEditApiRequest, UserEditApiResponse> {

    /** 管理者の編集処理中に発生したエラーを記録するロガー */
    private static final Logger LOG = LoggerFactory
            .getLogger(UserEditApiController.class);

    /** 編集対象の管理者と現在の権限を取得するサービス */
    private final RootLoginInfoSearchService rootLoginInfoSearchService;
    /** 管理者の基本情報やログイン情報に編集内容を反映するサービス */
    private final RootLoginInfoUpdateService rootLoginInfoUpdateService;
    /** 権限付与の内容を入れ替えるために既存の権限詳細を削除するサービス */
    private final RootUserRoleDetailMtDeleteService rootUserRoleDetailMtDeleteService;
    /** 編集後の管理者に付与する権限の明細を登録するサービス */
    private final RootUserRoleDetailMtCreateService rootUserRoleDetailMtCreateService;
    /** リクエストの権限コードを権限マスタのレコードに解決するサービス */
    private final RootRoleMtSearchService rootRoleMtSearchService;
    /** ログインと同じ設定のパスワード保存処理 */
    private final PasswordEncoder passwordEncoder;
    /** 管理者情報の更新と権限の入れ替えを一括で確定する処理 */
    private final UserWriteTransaction userWriteTransaction;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     一覧 API ごとの 1 ページあたりの表示件数を供給する設定
     * @param slack
     *     管理 API で発生した異常を Slack に通知するためのコンポーネント
     * @param rootLoginInfoSearchService
     *     編集対象の管理者と現在の権限を取得するサービス
     * @param rootLoginInfoUpdateService
     *     管理者の基本情報やログイン情報に編集内容を反映するサービス
     * @param rootUserRoleDetailMtDeleteService
     *     権限付与の内容を入れ替えるために既存の権限詳細を削除するサービス
     * @param rootUserRoleDetailMtCreateService
     *     編集後の管理者に付与する権限の明細を登録するサービス
     * @param rootRoleMtSearchService
     *     リクエストの権限コードを権限マスタのレコードに解決するサービス
     * @param passwordEncoder
     *     ログインと同じ設定のパスワード保存処理
     * @param userWriteTransaction
     *     管理者情報の更新と権限の入れ替えを一括で確定する処理
     */
    UserEditApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack, RootLoginInfoSearchService rootLoginInfoSearchService,
            RootLoginInfoUpdateService rootLoginInfoUpdateService,
            RootUserRoleDetailMtDeleteService rootUserRoleDetailMtDeleteService,
            RootUserRoleDetailMtCreateService rootUserRoleDetailMtCreateService,
            RootRoleMtSearchService rootRoleMtSearchService, PasswordEncoder passwordEncoder,
            UserWriteTransaction userWriteTransaction) {
        super(applicationProperties, slack);
        this.rootLoginInfoSearchService = rootLoginInfoSearchService;
        this.rootLoginInfoUpdateService = rootLoginInfoUpdateService;
        this.rootUserRoleDetailMtDeleteService = rootUserRoleDetailMtDeleteService;
        this.rootUserRoleDetailMtCreateService = rootUserRoleDetailMtCreateService;
        this.rootRoleMtSearchService = rootRoleMtSearchService;
        this.passwordEncoder = passwordEncoder;
        this.userWriteTransaction = userWriteTransaction;
    }

    /**
     * 編集対象を検索し、権限とログイン情報の変更を一括で確定する。
     *
     * @param seqLoginId
     *     ログインID
     * @param request
     *     ユーザ編集APIリクエスト
     * @return ユーザ編集APIレスポンス
     */
    @PutMapping(value = "user/{seq_login_id}", produces = {
            MediaType.APPLICATION_JSON_VALUE })
    public ResponseEntity<UserEditApiResponse> edit(
            @PathVariable(name = "seq_login_id", required = true) Long seqLoginId,
            @Valid @RequestBody UserEditApiRequest request) {

        String password = request.getPassword();
        if (password != null && !password.isEmpty() && !PasswordConfig.isValidInput(password)) {
            return ResponseEntity.badRequest()
                    .body(getErrorResponse("password must be at most 72 bytes in UTF-8"));
        }
        List<CompositeRootUserInfo> userRoleList = rootLoginInfoSearchService
                .findCompositeUserById(seqLoginId);
        if (CollectionUtil.isEmpty(userRoleList)) {
            // 登録データが存在しない場合
            return ResponseEntity.badRequest()
                    .body(getErrorResponse("data illegal error"));
        }

        try {
            userWriteTransaction.execute(() -> {
                CompositeRootUserInfo userRole = userRoleList.getFirst();
                replaceRoles(userRole.getSeqRootUserRoleMngMtId(), request);
                updateRootLoginInfo(userRole, request);
                return null;
            });
        } catch (WriteFailure e) {
            LOG.error("データの更新に失敗しました", e.getCause());
            slack.sendError(ContentType.ROOT, e.getCause());
            return ResponseEntity.badRequest()
                    .body(getErrorResponse("data update error"));
        }
        return ResponseEntity.ok(getSuccessResponse());
    }

    /**
     * 管理者の既存権限を削除し、要求された権限を登録する。
     *
     * @param seqRootUserRoleMngMtId
     *     管理者の権限管理マスタID
     * @param request
     *     新しい権限を指定する編集内容
     */
    private void replaceRoles(Long seqRootUserRoleMngMtId, UserEditApiRequest request) {
        rootUserRoleDetailMtDeleteService.deleteByUser(seqRootUserRoleMngMtId);
        List<RootRoleMt> mtList = rootRoleMtSearchService
                .findByRoles(request.getRoles()
                        .stream()
                        .map(e -> e.getValue())
                        .collect(Collectors.toList()));
        for (RootRoleMt roleMt : mtList) {
            RootUserRoleDetailMt mt = new RootUserRoleDetailMt();
            mt.setSeqRootUserRoleMngMtId(seqRootUserRoleMngMtId);
            mt.setSeqRootRoleMtId(roleMt.getSeqRootRoleMtId());
            rootUserRoleDetailMtCreateService.create(mt);
        }
    }

    @Override
    protected UserEditApiResponse getResponse() {
        return new UserEditApiResponse();
    }

    /**
     * 管理者サイト用ログイン情報を更新する
     *
     * @param beforeData
     *     更新前データ
     * @param request
     *     ユーザ編集APIリクエスト
     */
    private void updateRootLoginInfo(CompositeRootUserInfo beforeData,
            UserEditApiRequest request) {

        RootLoginInfo entity = new RootLoginInfo();
        entity.setSeqRootLoginInfoId(beforeData.getSeqRootLoginInfoId());
        entity.setSeqRootUserRoleMngMtId(beforeData.getSeqRootUserRoleMngMtId());
        entity.setPasswordExpire(request.getPasswordExpire());
        entity.setRemarks(request.getRemarks());
        entity.setDeleteFlag(request.isDeleteFlag() ? CommonFlag.TRUE.get()
                : CommonFlag.FALSE.get());

        if (StringUtil.hasValue(request.getPassword())) {
            entity.setPassword(passwordEncoder.encode(request.getPassword()));
        }
        rootLoginInfoUpdateService.update(entity);
    }

}
