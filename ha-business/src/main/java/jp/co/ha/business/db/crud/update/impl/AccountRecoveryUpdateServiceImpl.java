package jp.co.ha.business.db.crud.update.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.db.crud.update.AccountRecoveryUpdateService;
import jp.co.ha.db.mapper.UserMapper;
import jp.co.ha.db.mapper.UserRecoveryMailRequestMapper;
import jp.co.ha.db.mapper.UserRecoveryTokenMapper;

/**
 * 回復処理のパスワード、トークンの利用状態と送信依頼の進行状態を更新する。
 *
 * @version 1.0.0
 */
@Service
public class AccountRecoveryUpdateServiceImpl implements AccountRecoveryUpdateService {

    /** 回復対象ユーザを操作する。 */
    private final UserMapper userMapper;
    /** 回復トークンを操作する。 */
    private final UserRecoveryTokenMapper tokenMapper;
    /** 回復メール送信依頼を操作する。 */
    private final UserRecoveryMailRequestMapper mailMapper;

    /**
     * 回復処理に使用するMapperを設定する。
     *
     * @param userMapper
     *     回復対象ユーザのMapper
     * @param tokenMapper
     *     回復トークンのMapper
     * @param mailMapper
     *     回復メール送信依頼のMapper
     */
    AccountRecoveryUpdateServiceImpl(UserMapper userMapper,
            UserRecoveryTokenMapper tokenMapper,
            UserRecoveryMailRequestMapper mailMapper) {
        this.userMapper = userMapper;
        this.tokenMapper = tokenMapper;
        this.mailMapper = mailMapper;
    }

    @Override
    public int resetPassword(long userId, long version, String passwordHash) {
        return userMapper.resetPassword(userId, version, passwordHash);
    }

    @Override
    public int consumeToken(long tokenId, long userId) {
        return tokenMapper.consumeToken(tokenId, userId);
    }

    @Override
    public void revokeUnsentToken(byte[] digest) {
        tokenMapper.revokeUnsentToken(digest);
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
