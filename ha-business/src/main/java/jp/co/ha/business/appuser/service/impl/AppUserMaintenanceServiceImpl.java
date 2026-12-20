package jp.co.ha.business.appuser.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.appuser.service.AppUserMaintenanceService;
import jp.co.ha.business.user.service.UserAccountService;
import jp.co.ha.db.entity.DashboardUserInfo;

/**
 * 管理者による一般利用者の編集の実装。
 *
 * @version 1.0.0
 */
@Service
public class AppUserMaintenanceServiceImpl implements AppUserMaintenanceService {

    /** 編集対象の利用者を確認し、変更内容を保存するコンポーネント */
    private final UserAccountService userAccountService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param userAccountService
     *     編集対象の利用者を確認し、変更内容を保存するコンポーネント
     */
    public AppUserMaintenanceServiceImpl(UserAccountService userAccountService) {
        this.userAccountService = userAccountService;
    }

    @Override
    public boolean edit(DashboardUserInfo user) {
        if (userAccountService.findById(user.getSeqUserId()).isEmpty()) {
            return false;
        }
        userAccountService.updateUserById(user);
        return true;
    }
}
