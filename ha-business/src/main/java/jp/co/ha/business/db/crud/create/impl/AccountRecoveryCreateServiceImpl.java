package jp.co.ha.business.db.crud.create.impl;

import java.time.LocalDateTime;

import org.springframework.stereotype.Service;

import jp.co.ha.business.db.crud.create.AccountRecoveryCreateService;
import jp.co.ha.db.mapper.custom.AccountRecoveryMapper;
import jp.co.ha.db.mapper.custom.RecoveryMailMapper;

/**
 * 回復トークンと送信依頼を登録し、回復受付の試行を記録する。
 *
 * @version 1.0.0
 */
@Service
public class AccountRecoveryCreateServiceImpl implements AccountRecoveryCreateService {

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
    AccountRecoveryCreateServiceImpl(AccountRecoveryMapper accountMapper,
            RecoveryMailMapper mailMapper) {
        this.accountMapper = accountMapper;
        this.mailMapper = mailMapper;
    }

    @Override
    public int insertToken(long userId,
            byte[] digest, long version, String addressFingerprint, LocalDateTime issuedAt) {
        return accountMapper.insertToken(userId, digest, version, addressFingerprint, issuedAt);
    }

    @Override
    public void enqueue(String address, long lifetimeSeconds) {
        mailMapper.enqueue(address, lifetimeSeconds);
    }

    @Override
    public void countAttempt(String action,
            byte[] key, LocalDateTime window, LocalDateTime expires, int ceiling) {
        mailMapper.countAttempt(action, key, window, expires, ceiling);
    }
}
