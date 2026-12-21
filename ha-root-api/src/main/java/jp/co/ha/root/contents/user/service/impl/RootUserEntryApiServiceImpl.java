package jp.co.ha.root.contents.user.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.user.service.RootUserRegistrationService;
import jp.co.ha.root.contents.user.request.UserEntryApiRequest;
import jp.co.ha.root.contents.user.service.RootUserEntryApiService;

/**
 * 管理者の入力項目の変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class RootUserEntryApiServiceImpl implements RootUserEntryApiService {

    /** 管理者の登録・更新 */
    private final RootUserRegistrationService rootUserRegistrationService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param rootUserRegistrationService
     *     管理者の登録・更新
     */
    public RootUserEntryApiServiceImpl(RootUserRegistrationService rootUserRegistrationService) {
        this.rootUserRegistrationService = rootUserRegistrationService;
    }

    @Override
    public Long entry(UserEntryApiRequest request) {
        return rootUserRegistrationService.register(request.getPassword(), request.getConfPassword());
    }
}
