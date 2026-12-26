package jp.co.ha.business.db.crud.impl;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import jp.co.ha.business.db.crud.DashboardUserRecoverySearchService;
import jp.co.ha.common.crypt.Crypter;
import jp.co.ha.db.dto.DashboardUserRecoveryInfo;
import jp.co.ha.db.dto.RecoveryMailRequest;
import jp.co.ha.db.dto.RecoveryToken;
import jp.co.ha.db.mapper.DashboardUserInfoMapper;
import jp.co.ha.db.mapper.UserRecoveryMailRequestMapper;
import jp.co.ha.db.mapper.UserRecoveryThrottleMapper;
import jp.co.ha.db.mapper.UserRecoveryTokenMapper;

/**
 * 回復処理で使用するユーザ情報、トークンと送信依頼を取得する。<br>
 * 行ロックを伴う検索は呼び出し元のトランザクション内で実行する。
 *
 * @version 1.0.0
 */
@Service
public class DashboardUserRecoverySearchServiceImpl implements DashboardUserRecoverySearchService {

    /** メールアドレスの照合に使用する暗号処理 */
    private final Crypter crypter;
    /** 回復対象ユーザを操作する。 */
    private final DashboardUserInfoMapper dashboardUserInfoMapper;
    /** 回復トークンを操作する。 */
    private final UserRecoveryTokenMapper tokenMapper;
    /** 回復メール送信依頼を操作する。 */
    private final UserRecoveryMailRequestMapper mailMapper;
    /** 回復操作の試行制限を操作する。 */
    private final UserRecoveryThrottleMapper throttleMapper;

    /**
     * 回復処理に使用するMapperを設定する。
     *
     * @param crypter
     *     ログイン名を保存形式に変換する暗号処理
     * @param dashboardUserInfoMapper
     *     回復対象ユーザのMapper
     * @param tokenMapper
     *     回復トークンのMapper
     * @param mailMapper
     *     回復メール送信依頼のMapper
     * @param throttleMapper
     *     回復操作の試行制限のMapper
     */
    DashboardUserRecoverySearchServiceImpl(@Qualifier("aesCrypter") Crypter crypter,
            DashboardUserInfoMapper dashboardUserInfoMapper,
            UserRecoveryTokenMapper tokenMapper,
            UserRecoveryMailRequestMapper mailMapper,
            UserRecoveryThrottleMapper throttleMapper) {
        this.crypter = crypter;
        this.dashboardUserInfoMapper = dashboardUserInfoMapper;
        this.tokenMapper = tokenMapper;
        this.mailMapper = mailMapper;
        this.throttleMapper = throttleMapper;
    }

    @Override
    public List<DashboardUserRecoveryInfo> findByAddress(String address) {
        return dashboardUserInfoMapper.findByAddress(address);
    }

    @Override
    public DashboardUserRecoveryInfo findActiveDashboardUser(long seqUserId) {
        return dashboardUserInfoMapper.findActiveDashboardUser(seqUserId);
    }

    @Override
    public DashboardUserRecoveryInfo lockActiveDashboardUser(long seqUserId) {
        return dashboardUserInfoMapper.lockActiveDashboardUser(seqUserId);
    }

    @Override
    public Long findLoginVersion(long seqUserId, String passwordHash, String mailAddress) {
        return dashboardUserInfoMapper.findLoginVersion(seqUserId, passwordHash, crypter.encrypt(mailAddress));
    }

    @Override
    public Long findCurrentVersion(long seqUserId) {
        return dashboardUserInfoMapper.findCurrentVersion(seqUserId);
    }

    @Override
    public RecoveryToken findValidTokenByDigest(long seqUserId, byte[] digest) {
        return tokenMapper.findValidTokenByDigest(seqUserId, digest);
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
