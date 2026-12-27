package jp.co.ha.root.contents.user.service;

import org.springframework.stereotype.Service;

import jp.co.ha.business.user.service.RootUserUpdateService;
import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.root.contents.user.request.UserEditApiRequest;

/**
 * 管理者の入力項目の変換。
 *
 * @version 1.0.0
 */
@Service
public class RootUserEditApiService {

    /** 管理者の登録・更新 */
    private final RootUserUpdateService rootUserUpdateService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param rootUserUpdateService
     *     管理者の登録・更新
     */
    RootUserEditApiService(RootUserUpdateService rootUserUpdateService) {
        this.rootUserUpdateService = rootUserUpdateService;
    }

    /**
     * 入力内容を管理者の業務処理に渡す。
     *
     * @param seqLoginId
     *     管理者サイトユーザログイン情報ID
     * @param request
     *     入力内容
     */
    public void edit(Long seqLoginId, UserEditApiRequest request) {
        RootLoginInfo changes = new RootLoginInfo();
        changes.setPassword(request.getPassword());
        changes.setPasswordExpire(request.getPasswordExpire());
        changes.setRemarks(request.getRemarks());
        changes.setDeleteFlag(request.isDeleteFlag());
        rootUserUpdateService.update(seqLoginId, changes, request.getRoles(), request.getCurrentPassword());
    }
}
