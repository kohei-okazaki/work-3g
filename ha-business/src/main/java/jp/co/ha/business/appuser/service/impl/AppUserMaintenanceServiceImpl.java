package jp.co.ha.business.appuser.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.appuser.service.AppUserMaintenanceService;
import jp.co.ha.business.user.service.UserAccountService;
import jp.co.ha.db.entity.User;

/**
 * 管理者による一般利用者の編集の実装。
 *
 * @version 1.0.0
 */
@Service
public class AppUserMaintenanceServiceImpl implements AppUserMaintenanceService {

    /** 編集対象の利用者を確認し、変更内容を保存するコンポーネント */
    private final UserAccountService userComponent;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param userComponent
     *     編集対象の利用者を確認し、変更内容を保存するコンポーネント
     */
    public AppUserMaintenanceServiceImpl(UserAccountService userComponent) {
        this.userComponent = userComponent;
    }

    @Override
    public boolean edit(User user) {
        if (userComponent.findById(user.getSeqUserId()).isEmpty()) {
            return false;
        }
        userComponent.updateUserById(user);
        return true;
    }
}
