package jp.co.ha.business.db.crud.delete.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.db.crud.delete.AccountRecoveryDeleteService;
import jp.co.ha.db.mapper.custom.AccountRecoveryMapper;
import jp.co.ha.db.mapper.custom.RecoveryMailMapper;

/**
 * 処理済みの回復メール依頼と、期限切れになった回復用データを削除する。
 *
 * @version 1.0.0
 */
@Service
public class AccountRecoveryDeleteServiceImpl implements AccountRecoveryDeleteService {

    /** 回復対象とトークンを操作するマッパー */
    private final AccountRecoveryMapper accountMapper;

    /** 送信依頼と発行制限を操作するマッパー */
    private final RecoveryMailMapper mailMapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param accountMapper
     *     回復対象とトークンを操作するマッパー
     * @param mailMapper
     *     送信依頼と発行制限を操作するマッパー
     */
    AccountRecoveryDeleteServiceImpl(AccountRecoveryMapper accountMapper,
            RecoveryMailMapper mailMapper) {
        this.accountMapper = accountMapper;
        this.mailMapper = mailMapper;
    }

    @Override
    public void deleteRequest(long requestId) {
        mailMapper.deleteRequest(requestId);
    }

    @Override
    public int deleteExpiredSending() {
        return mailMapper.deleteExpiredSending();
    }

    @Override
    public void deleteExpiredPending() {
        mailMapper.deleteExpiredPending();
    }

    @Override
    public void deleteExpiredThrottle() {
        mailMapper.deleteExpiredThrottle();
    }

    @Override
    public void deleteExpiredTokens() {
        accountMapper.deleteExpiredTokens();
    }
}
