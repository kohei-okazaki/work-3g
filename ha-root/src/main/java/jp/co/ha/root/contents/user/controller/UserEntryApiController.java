package jp.co.ha.root.contents.user.controller;

import java.util.Arrays;

import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.db.crud.create.RootLoginInfoCreateService;
import jp.co.ha.business.db.crud.create.RootUserRoleDetailMtCreateService;
import jp.co.ha.business.db.crud.create.RootUserRoleMngMtCreateService;
import jp.co.ha.business.db.crud.read.RootRoleMtSearchService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.io.encodeanddecode.HashEncoder;
import jp.co.ha.common.io.encodeanddecode.annotation.Sha256;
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
    /** SHA-256ハッシュ化 */
    private final HashEncoder hashEncoder;
    /** 管理者のログイン情報と権限を一括で確定するトランザクションマネージャー */
    private final PlatformTransactionManager transactionManager;
    /** トランザクション定義 */
    private final DefaultTransactionDefinition defaultTransactionDefinition;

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
     * @param hashEncoder
     *     SHA-256ハッシュ化
     * @param transactionManager
     *     管理者のログイン情報と権限を一括で確定するトランザクションマネージャー
     * @param defaultTransactionDefinition
     *     トランザクション定義
     */
    UserEntryApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack, RootRoleMtSearchService rootRoleMtSearchService,
            RootUserRoleMngMtCreateService rootUserRoleMngMtCreateService,
            RootUserRoleDetailMtCreateService rootUserRoleDetailMtCreateService,
            RootLoginInfoCreateService createService, @Sha256 HashEncoder hashEncoder,
            PlatformTransactionManager transactionManager,
            @Qualifier("transactionDefinition") DefaultTransactionDefinition defaultTransactionDefinition) {
        super(applicationProperties, slack);
        this.rootRoleMtSearchService = rootRoleMtSearchService;
        this.rootUserRoleMngMtCreateService = rootUserRoleMngMtCreateService;
        this.rootUserRoleDetailMtCreateService = rootUserRoleDetailMtCreateService;
        this.createService = createService;
        this.hashEncoder = hashEncoder;
        this.transactionManager = transactionManager;
        this.defaultTransactionDefinition = defaultTransactionDefinition;
    }

    /**
     * ユーザ登録処理
     *
     * @param request
     *     ユーザ登録APIリクエスト
     * @return ユーザ登録APIレスポンス
     * @throws BaseException
     *     ハッシュ化に失敗した場合
     */
    @PostMapping(value = "user", produces = { MediaType.APPLICATION_JSON_VALUE })
    public ResponseEntity<UserEntryApiResponse> entry(
            @Valid @RequestBody UserEntryApiRequest request) throws BaseException {

        if (!request.getPassword().equals(request.getConfPassword())) {
            // パスワードと確認用パスワードが一致しない場合
            return ResponseEntity.badRequest()
                    .body(getErrorResponse("password and conf_password is not match"));
        }

        // トランザクション開始
        TransactionStatus status = transactionManager
                .getTransaction(defaultTransactionDefinition);

        try {

            // 照会権限のマスタを取得
            RootRoleMt refRoleMt = rootRoleMtSearchService
                    .findByRoles(Arrays.asList(RootRoleType.REF.getValue())).getFirst();

            // 管理者サイトユーザ権限管理マスタを登録
            RootUserRoleMngMt mngMt = new RootUserRoleMngMt();
            rootUserRoleMngMtCreateService.create(mngMt);

            // 管理者サイトユーザ権限詳細マスタを登録
            RootUserRoleDetailMt detailMt = new RootUserRoleDetailMt();
            detailMt.setSeqRootUserRoleMngMtId(mngMt.getSeqRootUserRoleMngMtId());
            detailMt.setSeqRootRoleMtId(refRoleMt.getSeqRootRoleMtId());
            rootUserRoleDetailMtCreateService.create(detailMt);

            // 管理者サイトユーザログイン情報を登録
            RootLoginInfo entity = new RootLoginInfo();
            entity.setSeqRootUserRoleMngMtId(mngMt.getSeqRootUserRoleMngMtId());
            entity.setPassword(
                    hashEncoder.encode(request.getPassword(), ""));
            entity.setPasswordExpire(
                    DateTimeUtil.addMonth(DateTimeUtil.getSysDate().toLocalDate(), 6));
            entity.setDeleteFlag(false);

            createService.create(entity);

            // 正常にDB登録出来た場合、コミット
            transactionManager.commit(status);

            UserEntryApiResponse response = getSuccessResponse();
            response.setSeqLoginId(entity.getSeqRootLoginInfoId());

            return ResponseEntity.ok(response);

        } catch (Exception e) {

            LOG.error("データの登録に失敗しました", e);
            slack.sendError(ContentType.ROOT, e);
            // 登録処理中にエラーが起きた場合、ロールバック
            transactionManager.rollback(status);

            // エラーレスポンスを返却
            return ResponseEntity.badRequest()
                    .body(getErrorResponse("data regist error"));
        }

    }

    @Override
    protected UserEntryApiResponse getResponse() {
        return new UserEntryApiResponse();
    }

}
