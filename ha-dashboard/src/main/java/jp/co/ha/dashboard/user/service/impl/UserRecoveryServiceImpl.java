package jp.co.ha.dashboard.user.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.recovery.RecoveryDeniedException;
import jp.co.ha.business.recovery.RecoveryGrant;
import jp.co.ha.business.recovery.dto.ConfirmedPassword;
import jp.co.ha.business.recovery.service.DashboardUserRecoveryService;
import jp.co.ha.business.recovery.service.RecoveryMailQueueService;
import jp.co.ha.dashboard.user.service.UserRecoveryService;

/**
 * 回復申請と再設定の画面から業務処理への橋渡しの実装。
 *
 * @version 1.0.0
 */
@Service
public class UserRecoveryServiceImpl implements UserRecoveryService {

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
    public UserRecoveryServiceImpl(DashboardUserRecoveryService dashboardUserRecoveryService,
            RecoveryMailQueueService recoveryMailQueueService) {
        this.dashboardUserRecoveryService = dashboardUserRecoveryService;
        this.recoveryMailQueueService = recoveryMailQueueService;
    }

    @Override
    public void requestMail(String address, String source) {
        recoveryMailQueueService.requestMail(address, source);
    }

    @Override
    public RecoveryGrant openLink(long seqUserId, String token, String source) {
        if (!recoveryMailQueueService.allowLinkCheck(source)) {
            throw new RecoveryDeniedException();
        }
        return dashboardUserRecoveryService.openLink(seqUserId, token);
    }

    @Override
    public void checkGrant(RecoveryGrant grant) {
        dashboardUserRecoveryService.checkGrant(grant);
    }

    @Override
    public ConfirmedPassword preparePassword(RecoveryGrant grant, String password) {
        return dashboardUserRecoveryService.preparePassword(grant, password);
    }

    @Override
    public void resetPassword(RecoveryGrant grant, String hash) {
        dashboardUserRecoveryService.resetPassword(grant, hash);
    }
}
