package jp.co.ha.business.db.crud.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.db.crud.DashboardUserRecoveryUpdateService;
import jp.co.ha.db.mapper.DashboardUserInfoMapper;
import jp.co.ha.db.mapper.UserRecoveryMailRequestMapper;
import jp.co.ha.db.mapper.UserRecoveryTokenMapper;

/**
 * 回復処理のパスワード、トークンの利用状態と送信依頼の進行状態を更新する。
 *
 * @version 1.0.0
 */
@Service
public class DashboardUserRecoveryUpdateServiceImpl implements DashboardUserRecoveryUpdateService {

    /** 回復対象ユーザを操作する。 */
    private final DashboardUserInfoMapper dashboardUserInfoMapper;
    /** 回復トークンを操作する。 */
    private final UserRecoveryTokenMapper tokenMapper;
    /** 回復メール送信依頼を操作する。 */
    private final UserRecoveryMailRequestMapper mailMapper;

    /**
     * 回復処理に使用するMapperを設定する。
     *
     * @param dashboardUserInfoMapper
     *     回復対象ユーザのMapper
     * @param tokenMapper
     *     回復トークンのMapper
     * @param mailMapper
     *     回復メール送信依頼のMapper
     */
    DashboardUserRecoveryUpdateServiceImpl(DashboardUserInfoMapper dashboardUserInfoMapper,
            UserRecoveryTokenMapper tokenMapper,
            UserRecoveryMailRequestMapper mailMapper) {
        this.dashboardUserInfoMapper = dashboardUserInfoMapper;
        this.tokenMapper = tokenMapper;
        this.mailMapper = mailMapper;
    }

    @Override
    public int resetPassword(long seqUserId, long version, String passwordHash) {
        return dashboardUserInfoMapper.resetPassword(seqUserId, version, passwordHash);
    }

    @Override
    public int consumeToken(long tokenId, long seqUserId) {
        return tokenMapper.consumeToken(tokenId, seqUserId);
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
