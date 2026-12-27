package jp.co.ha.business.db.crud;

import org.springframework.stereotype.Service;

import jp.co.ha.db.mapper.UserRecoveryMailRequestMapper;
import jp.co.ha.db.mapper.UserRecoveryThrottleMapper;
import jp.co.ha.db.mapper.UserRecoveryTokenMapper;

/**
 * 処理済みの回復メール依頼と、期限切れになった回復用データを削除する。
 *
 * @version 1.0.0
 */
@Service
public class DashboardUserRecoveryDeleteService {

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
    DashboardUserRecoveryDeleteService(UserRecoveryTokenMapper tokenMapper,
            UserRecoveryMailRequestMapper mailMapper,
            UserRecoveryThrottleMapper throttleMapper) {
        this.tokenMapper = tokenMapper;
        this.mailMapper = mailMapper;
        this.throttleMapper = throttleMapper;
    }

    /**
     * 処理が終わった依頼を削除する。
     *
     * @param requestId
     *     削除する回復メール送信依頼ID
     */
    public void deleteRequest(long requestId) {
        mailMapper.deleteRequest(requestId);
    }

    /**
     * 送信開始後に結果が記録されないまま期限切れになった依頼を削除する。
     *
     * @return 削除した行数
     */
    public int deleteExpiredSending() {
        return mailMapper.deleteExpiredSending();
    }

    /**
     * 受付後に期限を過ぎた未送信依頼を少量ずつ削除する。
     */
    public void deleteExpiredPending() {
        mailMapper.deleteExpiredPending();
    }

    /**
     * 集計時間窓が終わった制限データを少量ずつ削除する。
     */
    public void deleteExpiredThrottle() {
        throttleMapper.deleteExpiredThrottle();
    }

    /**
     * 有効期限を過ぎた新方式トークンを少量ずつ削除する。
     */
    public void deleteExpiredTokens() {
        tokenMapper.deleteExpiredTokens();
    }
}
