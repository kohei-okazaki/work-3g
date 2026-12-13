package jp.co.ha.root.contents.user.controller;

import java.util.Arrays;

import jakarta.validation.Valid;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.component.UserWriteTransaction;
import jp.co.ha.business.component.UserWriteTransaction.WriteFailure;
import jp.co.ha.business.config.PasswordConfig;
import jp.co.ha.business.db.crud.create.RootLoginInfoCreateService;
import jp.co.ha.business.db.crud.create.RootUserRoleDetailMtCreateService;
import jp.co.ha.business.db.crud.create.RootUserRoleMngMtCreateService;
import jp.co.ha.business.db.crud.read.RootRoleMtSearchService;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.db.entity.RootRoleMt;
import jp.co.ha.db.entity.RootUserRoleDetailMt;
import jp.co.ha.db.entity.RootUserRoleMngMt;
import jp.co.ha.root.base.BaseRootApiController;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.user.request.UserEntryApiRequest;
import jp.co.ha.root.contents.user.response.UserEntryApiResponse;
import jp.co.ha.root.type.RootRoleType;

/**
 * ユーザ登録APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class UserEntryApiController
        extends BaseRootApiController<UserEntryApiRequest, UserEntryApiResponse> {

    /** 管理者の登録処理中に発生したエラーを記録するロガー */
    private static final Logger LOG = LoggerFactory
            .getLogger(UserEntryApiController.class);

    /** 登録リクエストで指定された権限コードのマスタ情報を取得するサービス */
    private final RootRoleMtSearchService rootRoleMtSearchService;
    /** 新規管理者と複数の権限詳細を関連付ける管理レコードを登録するサービス */
    private final RootUserRoleMngMtCreateService rootUserRoleMngMtCreateService;
    /** 新規管理者に付与する権限の明細を登録するサービス */
    private final RootUserRoleDetailMtCreateService rootUserRoleDetailMtCreateService;
    /** 新規管理者のログイン情報を保存するサービス */
    private final RootLoginInfoCreateService createService;
    /** ログインと同じ設定のパスワード保存処理 */
    private final PasswordEncoder passwordEncoder;
    /** 管理者のログイン情報と権限を一括で確定する処理 */
    private final UserWriteTransaction userWriteTransaction;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     一覧 API ごとの 1 ページあたりの表示件数を供給する設定
     * @param slack
     *     管理 API で発生した異常を Slack に通知するためのコンポーネント
     * @param rootRoleMtSearchService
     *     登録リクエストで指定された権限コードのマスタ情報を取得するサービス
     * @param rootUserRoleMngMtCreateService
     *     新規管理者と複数の権限詳細を関連付ける管理レコードを登録するサービス
     * @param rootUserRoleDetailMtCreateService
     *     新規管理者に付与する権限の明細を登録するサービス
     * @param createService
     *     新規管理者のログイン情報を保存するサービス
     * @param passwordEncoder
     *     ログインと同じ設定のパスワード保存処理
     * @param userWriteTransaction
     *     管理者のログイン情報と権限を一括で確定する処理
     */
    UserEntryApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack, RootRoleMtSearchService rootRoleMtSearchService,
            RootUserRoleMngMtCreateService rootUserRoleMngMtCreateService,
            RootUserRoleDetailMtCreateService rootUserRoleDetailMtCreateService,
            RootLoginInfoCreateService createService, PasswordEncoder passwordEncoder,
            UserWriteTransaction userWriteTransaction) {
        super(applicationProperties, slack);
        this.rootRoleMtSearchService = rootRoleMtSearchService;
        this.rootUserRoleMngMtCreateService = rootUserRoleMngMtCreateService;
        this.rootUserRoleDetailMtCreateService = rootUserRoleDetailMtCreateService;
        this.createService = createService;
        this.passwordEncoder = passwordEncoder;
        this.userWriteTransaction = userWriteTransaction;
    }

    /**
     * 管理者を登録し、書き込みの確定後に採番したログインIDを返す。
     *
     * @param request
     *     ユーザ登録APIリクエスト
     * @return ユーザ登録APIレスポンス
     */
    @PostMapping(value = "user", produces = { MediaType.APPLICATION_JSON_VALUE })
    public ResponseEntity<UserEntryApiResponse> entry(
            @Valid @RequestBody UserEntryApiRequest request) {

        if (!PasswordConfig.isValidInput(request.getPassword())) {
            return ResponseEntity.badRequest()
                    .body(getErrorResponse("password must be at most 72 bytes in UTF-8"));
        }
        if (!request.getPassword().equals(request.getConfPassword())) {
            // パスワードと確認用パスワードが一致しない場合
            return ResponseEntity.badRequest()
                    .body(getErrorResponse("password and conf_password is not match"));
        }

        Long seqLoginId;
        try {
            seqLoginId = userWriteTransaction.execute(() -> createUser(request));
        } catch (WriteFailure e) {
            LOG.error("データの登録に失敗しました", e.getCause());
            slack.sendError(ContentType.ROOT, e.getCause());
            return ResponseEntity.badRequest()
                    .body(getErrorResponse("data regist error"));
        }

        UserEntryApiResponse response = getSuccessResponse();
        response.setSeqLoginId(seqLoginId);
        return ResponseEntity.ok(response);
    }

    /**
     * 初期の照会権限とログイン情報を登録する。
     *
     * @param request
     *     管理者の登録内容
     * @return 採番したログインID
     */
    private Long createUser(UserEntryApiRequest request) {
        RootRoleMt refRoleMt = rootRoleMtSearchService
                .findByRoles(Arrays.asList(RootRoleType.REF.getValue())).getFirst();

        RootUserRoleMngMt mngMt = new RootUserRoleMngMt();
        rootUserRoleMngMtCreateService.create(mngMt);

        RootUserRoleDetailMt detailMt = new RootUserRoleDetailMt();
        detailMt.setSeqRootUserRoleMngMtId(mngMt.getSeqRootUserRoleMngMtId());
        detailMt.setSeqRootRoleMtId(refRoleMt.getSeqRootRoleMtId());
        rootUserRoleDetailMtCreateService.create(detailMt);

        RootLoginInfo entity = new RootLoginInfo();
        entity.setSeqRootUserRoleMngMtId(mngMt.getSeqRootUserRoleMngMtId());
        entity.setPassword(passwordEncoder.encode(request.getPassword()));
        entity.setPasswordExpire(
                DateTimeUtil.addMonth(DateTimeUtil.getSysDate().toLocalDate(), 6));
        entity.setDeleteFlag(false);
        createService.create(entity);
        return entity.getSeqRootLoginInfoId();
    }

    @Override
    protected UserEntryApiResponse getResponse() {
        return new UserEntryApiResponse();
    }

}
