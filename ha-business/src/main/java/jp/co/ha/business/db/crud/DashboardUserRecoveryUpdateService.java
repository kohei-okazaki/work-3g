package jp.co.ha.business.db.crud;

import org.springframework.stereotype.Service;

import jp.co.ha.db.mapper.DashboardUserInfoMapper;
import jp.co.ha.db.mapper.UserRecoveryMailRequestMapper;
import jp.co.ha.db.mapper.UserRecoveryTokenMapper;

/**
 * 回復処理のパスワード、トークンの利用状態と送信依頼の進行状態を更新する。
 *
 * @version 1.0.0
 */
@Service
public class DashboardUserRecoveryUpdateService {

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
    DashboardUserRecoveryUpdateService(DashboardUserInfoMapper dashboardUserInfoMapper,
            UserRecoveryTokenMapper tokenMapper,
            UserRecoveryMailRequestMapper mailMapper) {
        this.dashboardUserInfoMapper = dashboardUserInfoMapper;
        this.tokenMapper = tokenMapper;
        this.mailMapper = mailMapper;
    }

    /**
     * 回復バージョンが変わっていない対象のパスワードを更新する。
     *
     * @param seqUserId
     *     対象ユーザID
     * @param version
     *     更新直前のパスワード再設定の世代
     * @param passwordHash
     *     確認済みのパスワード（保存用ハッシュ値）
     * @return 更新した行数
     */
    public int resetPassword(long seqUserId, long version, String passwordHash) {
        return dashboardUserInfoMapper.resetPassword(seqUserId, version, passwordHash);
    }

    /**
     * 対象が一致する有効な未消費トークンに消費日時を設定する。
     *
     * @param tokenId
     *     更新対象の利用者回復トークン情報ID
     * @param seqUserId
     *     更新対象のユーザID
     * @return 更新した行数
     */
    public int consumeToken(long tokenId, long seqUserId) {
        return tokenMapper.consumeToken(tokenId, seqUserId);
    }

    /**
     * 送信が明示的に拒否されたメールのトークンを失効させる。
     *
     * @param digest
     *     送信依頼で発行した新方式のトークンダイジェスト
     */
    public void revokeUnsentToken(byte[] digest) {
        tokenMapper.revokeUnsentToken(digest);
    }

    /**
     * 外部送信の直前に送信開始済みの状態と試行回数を記録する。
     *
     * @param requestId
     *     送信を開始する回復メール送信依頼ID
     * @return 更新した行数
     */
    public int markSending(long requestId) {
        return mailMapper.markSending(requestId);
    }

    /**
     * 明示的な拒否後の再試行を、依頼の期限内で予定する。
     *
     * @param requestId
     *     再試行する回復メール送信依頼ID
     * @param delaySeconds
     *     次に処理できるまでの秒数
     * @return 更新した行数
     */
    public int retry(long requestId, long delaySeconds) {
        return mailMapper.retry(requestId, delaySeconds);
    }
}
