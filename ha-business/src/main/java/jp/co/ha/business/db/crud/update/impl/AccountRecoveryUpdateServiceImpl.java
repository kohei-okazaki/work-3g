package jp.co.ha.business.db.crud.update.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.db.crud.update.AccountRecoveryUpdateService;
import jp.co.ha.db.mapper.custom.AccountRecoveryMapper;
import jp.co.ha.db.mapper.custom.RecoveryMailMapper;

/**
 * 回復処理のパスワード、トークンの利用状態と送信依頼の進行状態を更新する。
 *
 * @version 1.0.0
 */
@Service
public class AccountRecoveryUpdateServiceImpl implements AccountRecoveryUpdateService {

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
    AccountRecoveryUpdateServiceImpl(AccountRecoveryMapper accountMapper,
            RecoveryMailMapper mailMapper) {
        this.accountMapper = accountMapper;
        this.mailMapper = mailMapper;
    }

    @Override
    public int resetPassword(long userId, long version, String passwordHash) {
        return accountMapper.resetPassword(userId, version, passwordHash);
    }

    @Override
    public int consumeToken(long tokenId, long userId) {
        return accountMapper.consumeToken(tokenId, userId);
    }

    @Override
    public void revokeUnsentToken(byte[] digest) {
        accountMapper.revokeUnsentToken(digest);
    }

    @Override
    public int markSending(long requestId) {
        return mailMapper.markSending(requestId);
    }

    @Override
    public int retry(long requestId, long delaySeconds) {
        return mailMapper.retry(requestId, delaySeconds);
    }
}
