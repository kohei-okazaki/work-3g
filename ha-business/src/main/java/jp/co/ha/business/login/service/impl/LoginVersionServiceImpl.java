package jp.co.ha.business.login.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.db.crud.AccountRecoverySearchService;
import jp.co.ha.business.login.service.LoginVersionService;

/**
 * パスワード再設定後のセッション検証の実装。
 *
 * @version 1.0.0
 */
@Service
public class LoginVersionServiceImpl implements LoginVersionService {

    /** アカウントの回復状態 */
    private final AccountRecoverySearchService accountRecoverySearchService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param accountRecoverySearchService
     *     アカウントの回復状態
     */
    public LoginVersionServiceImpl(AccountRecoverySearchService accountRecoverySearchService) {
        this.accountRecoverySearchService = accountRecoverySearchService;
    }

    @Override
    public Long findLoginVersion(long seqUserId, String hash) {
        return accountRecoverySearchService.findLoginVersion(seqUserId, hash);
    }

    @Override
    public Long findCurrentVersion(long seqUserId) {
        return accountRecoverySearchService.findCurrentVersion(seqUserId);
    }
}
