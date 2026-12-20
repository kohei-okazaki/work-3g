package jp.co.ha.root.contents.user.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.user.service.AdministratorRegistrationService;
import jp.co.ha.root.contents.user.request.UserEntryApiRequest;
import jp.co.ha.root.contents.user.service.AdministratorRegistrationApiService;

/**
 * 管理者の入力項目の変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class AdministratorRegistrationApiServiceImpl implements AdministratorRegistrationApiService {

    /** 管理者の登録・更新 */
    private final AdministratorRegistrationService accounts;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param accounts
     *     管理者の登録・更新
     */
    public AdministratorRegistrationApiServiceImpl(AdministratorRegistrationService accounts) {
        this.accounts = accounts;
    }

    @Override
    public Long entry(UserEntryApiRequest request) {
        return accounts.register(request.getPassword(), request.getConfPassword());
    }
}
