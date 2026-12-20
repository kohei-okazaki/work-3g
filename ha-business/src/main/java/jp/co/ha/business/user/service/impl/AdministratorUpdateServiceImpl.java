package jp.co.ha.business.user.service.impl;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import jp.co.ha.business.component.UserWriteTransaction;
import jp.co.ha.business.config.PasswordConfig;
import jp.co.ha.business.db.crud.RootLoginInfoSearchService;
import jp.co.ha.business.db.crud.RootLoginInfoWriteService;
import jp.co.ha.business.db.crud.RootRoleMtSearchService;
import jp.co.ha.business.db.crud.RootUserRoleDetailMtWriteService;
import jp.co.ha.business.user.exception.InvalidAdministratorInput;
import jp.co.ha.business.user.service.AdministratorUpdateService;
import jp.co.ha.business.user.type.RootRoleType;
import jp.co.ha.common.util.CollectionUtil;
import jp.co.ha.common.validator.PasswordPolicy;
import jp.co.ha.db.dto.CompositeRootUserInfo;
import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.db.entity.RootRoleMt;
import jp.co.ha.db.entity.RootUserRoleDetailMt;

/**
 * 管理者情報と権限明細の一括更新の実装。
 *
 * @version 1.0.0
 */
@Service
public class AdministratorUpdateServiceImpl implements AdministratorUpdateService {

    /** 編集対象の管理者と現在の権限を取得するサービス */
    private final RootLoginInfoSearchService rootLoginInfoSearchService;
    /** 管理者の基本情報やログイン情報に編集内容を反映するサービス */
    private final RootLoginInfoWriteService rootLoginInfoWriteService;
    /** 権限明細の置き換え */
    private final RootUserRoleDetailMtWriteService rootUserRoleDetailMtWriteService;
    /** リクエストの権限コードを権限マスタのレコードに解決するサービス */
    private final RootRoleMtSearchService rootRoleMtSearchService;
    /** ログインと同じ設定のパスワード保存処理 */
    private final PasswordEncoder passwordEncoder;
    /** 管理者情報の更新と権限の入れ替えを一括で確定する処理 */
    private final UserWriteTransaction userWriteTransaction;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param rootLoginInfoSearchService
     *     編集対象の管理者と現在の権限を取得するサービス
     * @param rootLoginInfoWriteService
     *     管理者の基本情報やログイン情報に編集内容を反映するサービス
     * @param rootUserRoleDetailMtWriteService
     *     権限明細の置き換え
     * @param rootRoleMtSearchService
     *     リクエストの権限コードを権限マスタのレコードに解決するサービス
     * @param passwordEncoder
     *     ログインと同じ設定のパスワード保存処理
     * @param userWriteTransaction
     *     管理者情報の更新と権限の入れ替えを一括で確定する処理
     */
    AdministratorUpdateServiceImpl(RootLoginInfoSearchService rootLoginInfoSearchService,
            RootLoginInfoWriteService rootLoginInfoWriteService,
            RootUserRoleDetailMtWriteService rootUserRoleDetailMtWriteService,
            RootRoleMtSearchService rootRoleMtSearchService,
            PasswordEncoder passwordEncoder,
            UserWriteTransaction userWriteTransaction) {
        this.rootLoginInfoSearchService = rootLoginInfoSearchService;
        this.rootLoginInfoWriteService = rootLoginInfoWriteService;
        this.rootUserRoleDetailMtWriteService = rootUserRoleDetailMtWriteService;
        this.rootRoleMtSearchService = rootRoleMtSearchService;
        this.passwordEncoder = passwordEncoder;
        this.userWriteTransaction = userWriteTransaction;
    }

    @Override
    public void update(Long seqLoginId, RootLoginInfo changes, List<RootRoleType> roles,
            String currentPassword) {
        String password = changes.getPassword();
        boolean changing = password != null && !password.isEmpty();
        if (changing && !PasswordPolicy.accepts(password)) {
            throw new InvalidAdministratorInput("password does not meet policy");
        }
        List<CompositeRootUserInfo> current = rootLoginInfoSearchService.findCompositeUserById(seqLoginId);
        if (CollectionUtil.isEmpty(current)) {
            throw new InvalidAdministratorInput("data illegal error");
        }
        if (changing && (!PasswordConfig.isValidInput(currentPassword)
                || !passwordEncoder.matches(currentPassword, current.getFirst().password()))) {
            throw new InvalidAdministratorInput("current_password is invalid");
        }
        userWriteTransaction.execute(() -> {
            CompositeRootUserInfo user = current.getFirst();
            replaceRoles(user.seqRootUserRoleMngMtId(), roles);
            updateRootLoginInfo(user, changes, changing);
            return null;
        });
    }

    /**
     * 指定の権限で明細を置き換える。
     *
     * @param seqRootUserRoleMngMtId
     *     管理者サイトユーザ権限管理マスタID
     * @param roles
     *     編集後の権限
     */
    private void replaceRoles(Long seqRootUserRoleMngMtId, List<RootRoleType> roles) {
        rootUserRoleDetailMtWriteService.deleteByUser(seqRootUserRoleMngMtId);
        List<RootRoleMt> mtList = rootRoleMtSearchService
                .findByRoles(roles
                        .stream()
                        .map(e -> e.getValue())
                        .collect(Collectors.toList()));
        for (RootRoleMt roleMt : mtList) {
            RootUserRoleDetailMt mt = new RootUserRoleDetailMt();
            mt.setSeqRootUserRoleMngMtId(seqRootUserRoleMngMtId);
            mt.setSeqRootRoleMtId(roleMt.getSeqRootRoleMtId());
            rootUserRoleDetailMtWriteService.create(mt);
        }
    }

    /**
     * パスワードが入力された場合のみハッシュ値を更新する。
     *
     * @param beforeData
     *     編集前の管理者
     * @param request
     *     変更内容
     * @param changing
     *     パスワード変更の本人確認が完了した場合はtrue
     */
    private void updateRootLoginInfo(CompositeRootUserInfo beforeData,
            RootLoginInfo request, boolean changing) {

        RootLoginInfo entity = new RootLoginInfo();
        entity.setSeqRootLoginInfoId(beforeData.seqRootLoginInfoId());
        entity.setSeqRootUserRoleMngMtId(beforeData.seqRootUserRoleMngMtId());
        entity.setPasswordExpire(request.getPasswordExpire());
        entity.setRemarks(request.getRemarks());
        entity.setDeleteFlag(request.getDeleteFlag());

        if (changing) {
            entity.setPassword(passwordEncoder.encode(request.getPassword()));
        }
        rootLoginInfoWriteService.update(entity);
    }
}
