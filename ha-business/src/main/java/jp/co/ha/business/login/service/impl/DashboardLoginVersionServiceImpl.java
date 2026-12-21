package jp.co.ha.business.login.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.db.crud.AccountRecoverySearchService;
import jp.co.ha.business.login.service.DashboardLoginVersionService;

/**
 * ログイン時と保護画面の要求時に利用者の認証世代を照合する。
 *
 * @version 1.0.0
 */
@Service
public class DashboardLoginVersionServiceImpl implements DashboardLoginVersionService {

    /** アカウントの回復状態 */
    private final AccountRecoverySearchService accountRecoverySearchService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param accountRecoverySearchService
     *     アカウントの回復状態
     */
    public DashboardLoginVersionServiceImpl(AccountRecoverySearchService accountRecoverySearchService) {
        this.accountRecoverySearchService = accountRecoverySearchService;
    }

    @Override
    public Long findLoginVersion(long seqUserId, String hash, String mailAddress) {
        return accountRecoverySearchService.findLoginVersion(seqUserId, hash, mailAddress);
    }

    @Override
    public Long findCurrentVersion(long seqUserId) {
        return accountRecoverySearchService.findCurrentVersion(seqUserId);
    }
}
