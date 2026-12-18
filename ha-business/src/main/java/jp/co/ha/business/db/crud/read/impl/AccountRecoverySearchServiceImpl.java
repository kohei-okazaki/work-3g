package jp.co.ha.business.db.crud.read.impl;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

import jp.co.ha.business.db.crud.read.AccountRecoverySearchService;
import jp.co.ha.db.entity.custom.RecoveryAccount;
import jp.co.ha.db.entity.custom.RecoveryMailRequest;
import jp.co.ha.db.entity.custom.RecoveryToken;
import jp.co.ha.db.mapper.UserMapper;
import jp.co.ha.db.mapper.UserRecoveryMailRequestMapper;
import jp.co.ha.db.mapper.UserRecoveryThrottleMapper;
import jp.co.ha.db.mapper.UserRecoveryTokenMapper;

/**
 * 回復処理で使用するユーザ情報、トークンと送信依頼を取得する。
 * 行ロックを伴う検索は呼び出し元のトランザクション内で実行する。
 *
 * @version 1.0.0
 */
@Service
public class AccountRecoverySearchServiceImpl implements AccountRecoverySearchService {

    /** 回復対象ユーザを操作する。 */
    private final UserMapper userMapper;
    /** 回復トークンを操作する。 */
    private final UserRecoveryTokenMapper tokenMapper;
    /** 回復メール送信依頼を操作する。 */
    private final UserRecoveryMailRequestMapper mailMapper;
    /** 回復操作の試行制限を操作する。 */
    private final UserRecoveryThrottleMapper throttleMapper;

    /**
     * 回復処理に使用するMapperを設定する。
     *
     * @param userMapper
     *     回復対象ユーザのMapper
     * @param tokenMapper
     *     回復トークンのMapper
     * @param mailMapper
     *     回復メール送信依頼のMapper
     * @param throttleMapper
     *     回復操作の試行制限のMapper
     */
    AccountRecoverySearchServiceImpl(UserMapper userMapper,
            UserRecoveryTokenMapper tokenMapper,
            UserRecoveryMailRequestMapper mailMapper,
            UserRecoveryThrottleMapper throttleMapper) {
        this.userMapper = userMapper;
        this.tokenMapper = tokenMapper;
        this.mailMapper = mailMapper;
        this.throttleMapper = throttleMapper;
    }

    @Override
    public List<RecoveryAccount> findByAddress(String address) {
        return userMapper.findByAddress(address);
    }

    @Override
    public RecoveryAccount findActiveAccount(long userId) {
        return userMapper.findActiveAccount(userId);
    }

    @Override
    public RecoveryAccount lockActiveAccount(long userId) {
        return userMapper.lockActiveAccount(userId);
    }

    @Override
    public Long findLoginVersion(long userId, String passwordHash) {
        return userMapper.findLoginVersion(userId, passwordHash);
    }

    @Override
    public Long findCurrentVersion(long userId) {
        return userMapper.findCurrentVersion(userId);
    }

    @Override
    public RecoveryToken findValidTokenByDigest(long userId, byte[] digest) {
        return tokenMapper.findValidTokenByDigest(userId, digest);
    }

    @Override
    public RecoveryToken findValidToken(long tokenId) {
        return tokenMapper.findValidToken(tokenId);
    }

    @Override
    public RecoveryToken lockToken(long tokenId) {
        return tokenMapper.lockToken(tokenId);
    }

    @Override
    public RecoveryMailRequest lockNextRequest() {
        return mailMapper.lockNextRequest();
    }

    @Override
    public int getAttempts(String action, byte[] key, LocalDateTime window) {
        return throttleMapper.getAttempts(action, key, window);
    }
}
