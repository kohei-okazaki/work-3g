package jp.co.ha.business.db.crud.read.impl;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

import jp.co.ha.business.db.crud.read.AccountRecoverySearchService;
import jp.co.ha.db.entity.custom.RecoveryAccount;
import jp.co.ha.db.entity.custom.RecoveryMailRequest;
import jp.co.ha.db.entity.custom.RecoveryToken;
import jp.co.ha.db.mapper.custom.AccountRecoveryMapper;
import jp.co.ha.db.mapper.custom.RecoveryMailMapper;

/**
 * 回復処理で使用するユーザ情報、トークンと送信依頼を取得する。
 * 行ロックを伴う検索は呼び出し元のトランザクション内で実行する。
 *
 * @version 1.0.0
 */
@Service
public class AccountRecoverySearchServiceImpl implements AccountRecoverySearchService {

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
    AccountRecoverySearchServiceImpl(AccountRecoveryMapper accountMapper,
            RecoveryMailMapper mailMapper) {
        this.accountMapper = accountMapper;
        this.mailMapper = mailMapper;
    }

    @Override
    public List<RecoveryAccount> findByAddress(String address) {
        return accountMapper.findByAddress(address);
    }

    @Override
    public RecoveryAccount findActiveAccount(long userId) {
        return accountMapper.findActiveAccount(userId);
    }

    @Override
    public RecoveryAccount lockActiveAccount(long userId) {
        return accountMapper.lockActiveAccount(userId);
    }

    @Override
    public Long findLoginVersion(long userId, String passwordHash) {
        return accountMapper.findLoginVersion(userId, passwordHash);
    }

    @Override
    public Long findCurrentVersion(long userId) {
        return accountMapper.findCurrentVersion(userId);
    }

    @Override
    public RecoveryToken findValidTokenByDigest(long userId, byte[] digest) {
        return accountMapper.findValidTokenByDigest(userId, digest);
    }

    @Override
    public RecoveryToken findValidToken(long tokenId) {
        return accountMapper.findValidToken(tokenId);
    }

    @Override
    public RecoveryToken lockToken(long tokenId) {
        return accountMapper.lockToken(tokenId);
    }

    @Override
    public RecoveryMailRequest lockNextRequest() {
        return mailMapper.lockNextRequest();
    }

    @Override
    public int getAttempts(String action, byte[] key, LocalDateTime window) {
        return mailMapper.getAttempts(action, key, window);
    }
}
