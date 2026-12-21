package jp.co.ha.root.contents.user.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.user.service.RootUserUpdateService;
import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.root.contents.user.request.UserEditApiRequest;
import jp.co.ha.root.contents.user.service.RootUserEditApiService;

/**
 * 管理者の入力項目の変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class RootUserEditApiServiceImpl implements RootUserEditApiService {

    /** 管理者の登録・更新 */
    private final RootUserUpdateService rootUserUpdateService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param rootUserUpdateService
     *     管理者の登録・更新
     */
    public RootUserEditApiServiceImpl(RootUserUpdateService rootUserUpdateService) {
        this.rootUserUpdateService = rootUserUpdateService;
    }

    @Override
    public void edit(Long seqLoginId, UserEditApiRequest request) {
        RootLoginInfo changes = new RootLoginInfo();
        changes.setPassword(request.getPassword());
        changes.setPasswordExpire(request.getPasswordExpire());
        changes.setRemarks(request.getRemarks());
        changes.setDeleteFlag(request.isDeleteFlag());
        rootUserUpdateService.update(seqLoginId, changes, request.getRoles(), request.getCurrentPassword());
    }
}
