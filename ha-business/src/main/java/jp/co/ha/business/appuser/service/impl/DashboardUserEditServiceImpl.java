package jp.co.ha.business.appuser.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.appuser.service.DashboardUserEditService;
import jp.co.ha.business.user.service.DashboardUserAccountService;
import jp.co.ha.db.entity.DashboardUserInfo;

/**
 * 管理者による一般利用者の編集の実装。
 *
 * @version 1.0.0
 */
@Service
public class DashboardUserEditServiceImpl implements DashboardUserEditService {

    /** 編集対象の利用者を確認し、変更内容を保存するコンポーネント */
    private final DashboardUserAccountService dashboardUserAccountService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param dashboardUserAccountService
     *     編集対象の利用者を確認し、変更内容を保存するコンポーネント
     */
    public DashboardUserEditServiceImpl(DashboardUserAccountService dashboardUserAccountService) {
        this.dashboardUserAccountService = dashboardUserAccountService;
    }

    @Override
    public boolean edit(DashboardUserInfo user) {
        if (dashboardUserAccountService.findById(user.getSeqUserId()).isEmpty()) {
            return false;
        }
        dashboardUserAccountService.updateSelectiveById(user);
        return true;
    }
}
