package jp.co.ha.business.db.crud.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.db.crud.DashboardUserRecoveryDeleteService;
import jp.co.ha.db.mapper.UserRecoveryMailRequestMapper;
import jp.co.ha.db.mapper.UserRecoveryThrottleMapper;
import jp.co.ha.db.mapper.UserRecoveryTokenMapper;

/**
 * 処理済みの回復メール依頼と、期限切れになった回復用データを削除する。
 *
 * @version 1.0.0
 */
@Service
public class DashboardUserRecoveryDeleteServiceImpl implements DashboardUserRecoveryDeleteService {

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
    DashboardUserRecoveryDeleteServiceImpl(UserRecoveryTokenMapper tokenMapper,
            UserRecoveryMailRequestMapper mailMapper,
            UserRecoveryThrottleMapper throttleMapper) {
        this.tokenMapper = tokenMapper;
        this.mailMapper = mailMapper;
        this.throttleMapper = throttleMapper;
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
        throttleMapper.deleteExpiredThrottle();
    }

    @Override
    public void deleteExpiredTokens() {
        tokenMapper.deleteExpiredTokens();
    }
}
