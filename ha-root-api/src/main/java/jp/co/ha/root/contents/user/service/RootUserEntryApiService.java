package jp.co.ha.root.contents.user.service;

import org.springframework.stereotype.Service;

import jp.co.ha.business.user.service.RootUserRegistrationService;
import jp.co.ha.root.contents.user.request.UserEntryApiRequest;

/**
 * 管理者の入力項目の変換。
 *
 * @version 1.0.0
 */
@Service
public class RootUserEntryApiService {

    /** 管理者の登録・更新 */
    private final RootUserRegistrationService rootUserRegistrationService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param rootUserRegistrationService
     *     管理者の登録・更新
     */
    public RootUserEntryApiService(RootUserRegistrationService rootUserRegistrationService) {
        this.rootUserRegistrationService = rootUserRegistrationService;
    }

    /**
     * 入力内容を管理者の業務処理に渡す。
     *
     * @param request
     *     入力内容
     * @return 管理者サイトユーザログイン情報ID
     */
    public Long entry(UserEntryApiRequest request) {
        return rootUserRegistrationService.register(request.getPassword(), request.getConfPassword());
    }
}
