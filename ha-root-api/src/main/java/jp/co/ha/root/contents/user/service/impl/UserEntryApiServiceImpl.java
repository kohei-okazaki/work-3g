package jp.co.ha.root.contents.user.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.user.service.AdministratorRegistrationService;
import jp.co.ha.root.contents.user.request.UserEntryApiRequest;
import jp.co.ha.root.contents.user.service.UserEntryApiService;

/**
 * 管理者の入力項目の変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class UserEntryApiServiceImpl implements UserEntryApiService {

    /** 管理者の登録・更新 */
    private final AdministratorRegistrationService administratorRegistrationService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param administratorRegistrationService
     *     管理者の登録・更新
     */
    public UserEntryApiServiceImpl(AdministratorRegistrationService administratorRegistrationService) {
        this.administratorRegistrationService = administratorRegistrationService;
    }

    @Override
    public Long entry(UserEntryApiRequest request) {
        return administratorRegistrationService.register(request.getPassword(), request.getConfPassword());
    }
}
