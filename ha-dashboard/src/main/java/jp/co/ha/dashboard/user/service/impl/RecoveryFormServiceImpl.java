package jp.co.ha.dashboard.user.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.recovery.RecoveryDeniedException;
import jp.co.ha.business.recovery.RecoveryGrant;
import jp.co.ha.business.recovery.dto.ConfirmedPassword;
import jp.co.ha.business.recovery.service.AccountRecoveryService;
import jp.co.ha.business.recovery.service.RecoveryMailQueueService;
import jp.co.ha.dashboard.user.service.RecoveryFormService;

/**
 * 回復申請と再設定の画面から業務処理への橋渡しの実装。
 *
 * @version 1.0.0
 */
@Service
public class RecoveryFormServiceImpl implements RecoveryFormService {

    /** 回復権限の確認と再設定 */
    private final AccountRecoveryService recovery;
    /** 回復申請の受付と試行回数の確認 */
    private final RecoveryMailQueueService queue;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param recovery
     *     回復権限の確認と再設定
     * @param queue
     *     回復申請の受付と試行回数の確認
     */
    public RecoveryFormServiceImpl(AccountRecoveryService recovery,
            RecoveryMailQueueService queue) {
        this.recovery = recovery;
        this.queue = queue;
    }

    @Override
    public void requestMail(String address, String source) {
        queue.requestMail(address, source);
    }

    @Override
    public RecoveryGrant openLink(long id, String token, String source) {
        if (!queue.allowLinkCheck(source)) {
            throw new RecoveryDeniedException();
        }
        return recovery.openLink(id, token);
    }

    @Override
    public void checkGrant(RecoveryGrant grant) {
        recovery.checkGrant(grant);
    }

    @Override
    public ConfirmedPassword preparePassword(RecoveryGrant grant, String password) {
        return recovery.preparePassword(grant, password);
    }

    @Override
    public void resetPassword(RecoveryGrant grant, String hash) {
        recovery.resetPassword(grant, hash);
    }
}
