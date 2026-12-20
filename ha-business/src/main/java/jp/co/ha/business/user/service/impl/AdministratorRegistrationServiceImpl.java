package jp.co.ha.business.user.service.impl;

import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import jp.co.ha.business.component.UserWriteTransaction;
import jp.co.ha.business.config.PasswordConfig;
import jp.co.ha.business.db.crud.RootLoginInfoWriteService;
import jp.co.ha.business.db.crud.RootRoleMtSearchService;
import jp.co.ha.business.db.crud.RootUserRoleDetailMtWriteService;
import jp.co.ha.business.db.crud.RootUserRoleMngMtCreateService;
import jp.co.ha.business.user.exception.InvalidAdministratorInput;
import jp.co.ha.business.user.service.AdministratorRegistrationService;
import jp.co.ha.business.user.type.RootRoleType;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.db.entity.RootRoleMt;
import jp.co.ha.db.entity.RootUserRoleDetailMt;
import jp.co.ha.db.entity.RootUserRoleMngMt;

/**
 * 管理者の登録と初期権限の割り当ての実装。
 *
 * @version 1.0.0
 */
@Service
public class AdministratorRegistrationServiceImpl implements AdministratorRegistrationService {

    /** 登録リクエストで指定された権限コードのマスタ情報を取得するサービス */
    private final RootRoleMtSearchService rootRoleMtSearchService;
    /** 新規管理者と複数の権限詳細を関連付ける管理レコードを登録するサービス */
    private final RootUserRoleMngMtCreateService rootUserRoleMngMtCreateService;
    /** 新規管理者に付与する権限の明細を登録するサービス */
    private final RootUserRoleDetailMtWriteService rootUserRoleDetailMtWriteService;
    /** 新規管理者のログイン情報を保存するサービス */
    private final RootLoginInfoWriteService rootLoginInfoWriteService;
    /** ログインと同じ設定のパスワード保存処理 */
    private final PasswordEncoder passwordEncoder;
    /** 管理者のログイン情報と権限を一括で確定する処理 */
    private final UserWriteTransaction userWriteTransaction;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param rootRoleMtSearchService
     *     登録リクエストで指定された権限コードのマスタ情報を取得するサービス
     * @param rootUserRoleMngMtCreateService
     *     新規管理者と複数の権限詳細を関連付ける管理レコードを登録するサービス
     * @param rootUserRoleDetailMtWriteService
     *     新規管理者に付与する権限の明細を登録するサービス
     * @param rootLoginInfoWriteService
     *     新規管理者のログイン情報を保存するサービス
     * @param passwordEncoder
     *     ログインと同じ設定のパスワード保存処理
     * @param userWriteTransaction
     *     管理者のログイン情報と権限を一括で確定する処理
     */
    AdministratorRegistrationServiceImpl(RootRoleMtSearchService rootRoleMtSearchService,
            RootUserRoleMngMtCreateService rootUserRoleMngMtCreateService,
            RootUserRoleDetailMtWriteService rootUserRoleDetailMtWriteService,
            RootLoginInfoWriteService rootLoginInfoWriteService,
            PasswordEncoder passwordEncoder,
            UserWriteTransaction userWriteTransaction) {
        this.rootRoleMtSearchService = rootRoleMtSearchService;
        this.rootUserRoleMngMtCreateService = rootUserRoleMngMtCreateService;
        this.rootUserRoleDetailMtWriteService = rootUserRoleDetailMtWriteService;
        this.rootLoginInfoWriteService = rootLoginInfoWriteService;
        this.passwordEncoder = passwordEncoder;
        this.userWriteTransaction = userWriteTransaction;
    }

    @Override
    public Long register(String password, String confirmation) {
        if (!PasswordConfig.isValidInput(password)) {
            throw new InvalidAdministratorInput("password must be at most 72 bytes in UTF-8");
        }
        if (!password.equals(confirmation)) {
            throw new InvalidAdministratorInput("password and conf_password is not match");
        }
        return userWriteTransaction.execute(() -> createUser(password));
    }

    /**
     * 照会権限と管理者情報を同一トランザクション内で登録する。
     *
     * @param password
     *     登録パスワード
     * @return 管理者サイトユーザログイン情報ID
     */
    private Long createUser(String password) {
        RootRoleMt refRoleMt = rootRoleMtSearchService
                .findByRoles(List.of(RootRoleType.REF.getValue())).getFirst();

        RootUserRoleMngMt mngMt = new RootUserRoleMngMt();
        rootUserRoleMngMtCreateService.create(mngMt);

        RootUserRoleDetailMt detailMt = new RootUserRoleDetailMt();
        detailMt.setSeqRootUserRoleMngMtId(mngMt.getSeqRootUserRoleMngMtId());
        detailMt.setSeqRootRoleMtId(refRoleMt.getSeqRootRoleMtId());
        rootUserRoleDetailMtWriteService.create(detailMt);

        RootLoginInfo entity = new RootLoginInfo();
        entity.setSeqRootUserRoleMngMtId(mngMt.getSeqRootUserRoleMngMtId());
        entity.setPassword(passwordEncoder.encode(password));
        entity.setPasswordExpire(
                DateTimeUtil.addMonth(DateTimeUtil.getSysDate().toLocalDate(), 6));
        entity.setDeleteFlag(false);
        rootLoginInfoWriteService.create(entity);
        return entity.getSeqRootLoginInfoId();
    }
}
