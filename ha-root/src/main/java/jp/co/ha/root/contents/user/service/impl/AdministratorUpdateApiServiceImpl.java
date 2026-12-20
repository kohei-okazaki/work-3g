package jp.co.ha.root.contents.user.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.user.service.AdministratorUpdateService;
import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.root.contents.user.request.UserEditApiRequest;
import jp.co.ha.root.contents.user.service.AdministratorUpdateApiService;

/**
 * 管理者の入力項目の変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class AdministratorUpdateApiServiceImpl implements AdministratorUpdateApiService {

    /** 管理者の登録・更新 */
    private final AdministratorUpdateService accounts;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param accounts
     *     管理者の登録・更新
     */
    public AdministratorUpdateApiServiceImpl(AdministratorUpdateService accounts) {
        this.accounts = accounts;
    }

    @Override
    public void edit(Long id, UserEditApiRequest request) {
        RootLoginInfo changes = new RootLoginInfo();
        changes.setPassword(request.getPassword());
        changes.setPasswordExpire(request.getPasswordExpire());
        changes.setRemarks(request.getRemarks());
        changes.setDeleteFlag(request.isDeleteFlag());
        accounts.update(id, changes, request.getRoles());
    }
}
