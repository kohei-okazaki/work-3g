package jp.co.ha.dashboard.user.service;

import org.springframework.stereotype.Service;

import jp.co.ha.business.recovery.RecoveryDeniedException;
import jp.co.ha.business.recovery.RecoveryGrant;
import jp.co.ha.business.recovery.dto.ConfirmedPassword;
import jp.co.ha.business.recovery.service.DashboardUserRecoveryService;
import jp.co.ha.business.recovery.service.RecoveryMailQueueService;

/**
 * 回復申請と再設定の画面から業務処理への橋渡し。
 *
 * @version 1.0.0
 */
@Service
public class UserRecoveryService {

    /** 回復権限の確認と再設定 */
    private final DashboardUserRecoveryService dashboardUserRecoveryService;
    /** 回復申請の受付と試行回数の確認 */
    private final RecoveryMailQueueService recoveryMailQueueService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param dashboardUserRecoveryService
     *     回復権限の確認と再設定
     * @param recoveryMailQueueService
     *     回復申請の受付と試行回数の確認
     */
    public UserRecoveryService(DashboardUserRecoveryService dashboardUserRecoveryService,
            RecoveryMailQueueService recoveryMailQueueService) {
        this.dashboardUserRecoveryService = dashboardUserRecoveryService;
        this.recoveryMailQueueService = recoveryMailQueueService;
    }

    /**
     * 回復申請を受け付ける。
     *
     * @param address
     *     申請先
     * @param source
     *     接続元
     */
    public void requestMail(String address, String source) {
        recoveryMailQueueService.requestMail(address, source);
    }

    /**
     * 接続元の試行回数を確認してリンクを検証する。
     *
     * @param seqUserId
     *     ユーザID
     * @param token
     *     回復トークン
     * @param source
     *     接続元
     * @return 回復権限
     * @throws RecoveryDeniedException
     *     回復リンクの照合が許可されない場合
     */
    public RecoveryGrant openLink(long seqUserId, String token, String source) {
        if (!recoveryMailQueueService.allowLinkCheck(source)) {
            throw new RecoveryDeniedException();
        }
        return dashboardUserRecoveryService.openLink(seqUserId, token);
    }

    /**
     * 回復権限を再確認する。
     *
     * @param grant
     *     セッションに保持した回復権限
     */
    public void checkGrant(RecoveryGrant grant) {
        dashboardUserRecoveryService.checkGrant(grant);
    }

    /**
     * パスワードを確認用に変換する。
     *
     * @param grant
     *     回復権限
     * @param password
     *     入力値
     * @return 確認済みパスワード
     */
    public ConfirmedPassword preparePassword(RecoveryGrant grant, String password) {
        return dashboardUserRecoveryService.preparePassword(grant, password);
    }

    /**
     * 確認済みのパスワードで再設定する。
     *
     * @param grant
     *     回復権限
     * @param hash
     *     確認済みのハッシュ
     */
    public void resetPassword(RecoveryGrant grant, String hash) {
        dashboardUserRecoveryService.resetPassword(grant, hash);
    }
}
