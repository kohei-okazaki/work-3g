package jp.co.ha.business.db.crud.impl;

import java.time.LocalDateTime;

import org.springframework.stereotype.Service;

import jp.co.ha.business.db.crud.DashboardUserRecoveryCreateService;
import jp.co.ha.db.mapper.UserRecoveryMailRequestMapper;
import jp.co.ha.db.mapper.UserRecoveryThrottleMapper;
import jp.co.ha.db.mapper.UserRecoveryTokenMapper;

/**
 * 回復トークンと送信依頼を登録し、回復受付の試行を記録する。
 *
 * @version 1.0.0
 */
@Service
public class DashboardUserRecoveryCreateServiceImpl implements DashboardUserRecoveryCreateService {

    /** 回復トークンを操作する。 */
    private final UserRecoveryTokenMapper tokenMapper;
    /** 回復メール送信依頼を操作する。 */
    private final UserRecoveryMailRequestMapper mailMapper;
    /** 回復操作の試行制限を操作する。 */
    private final UserRecoveryThrottleMapper throttleMapper;

    /**
     * 回復処理に使用するMapperを設定する。
     *
     * @param tokenMapper
     *     回復トークンのMapper
     * @param mailMapper
     *     回復メール送信依頼のMapper
     * @param throttleMapper
     *     回復操作の試行制限のMapper
     */
    DashboardUserRecoveryCreateServiceImpl(UserRecoveryTokenMapper tokenMapper,
            UserRecoveryMailRequestMapper mailMapper,
            UserRecoveryThrottleMapper throttleMapper) {
        this.tokenMapper = tokenMapper;
        this.mailMapper = mailMapper;
        this.throttleMapper = throttleMapper;
    }

    @Override
    public int insertToken(long seqUserId,
            byte[] digest, long version, String addressFingerprint, LocalDateTime issuedAt) {
        return tokenMapper.insertToken(seqUserId, digest, version, addressFingerprint, issuedAt);
    }

    @Override
    public void enqueue(String address, long lifetimeSeconds) {
        mailMapper.enqueue(address, lifetimeSeconds);
    }

    @Override
    public void countAttempt(String action,
            byte[] key, LocalDateTime window, LocalDateTime expires, int ceiling) {
        throttleMapper.countAttempt(action, key, window, expires, ceiling);
    }
}
