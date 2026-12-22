package jp.co.ha.business.dashboarduser.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.dashboarduser.service.DashboardUserEditService;
import jp.co.ha.business.user.service.DashboardUserService;
import jp.co.ha.db.entity.DashboardUserInfo;

/**
 * 管理者による一般利用者の編集の実装。
 *
 * @version 1.0.0
 */
@Service
public class DashboardUserEditServiceImpl implements DashboardUserEditService {

    /** 編集対象の利用者を確認し、変更内容を保存するコンポーネント */
    private final DashboardUserService dashboardUserService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param dashboardUserService
     *     編集対象の利用者を確認し、変更内容を保存するコンポーネント
     */
    public DashboardUserEditServiceImpl(DashboardUserService dashboardUserService) {
        this.dashboardUserService = dashboardUserService;
    }

    @Override
    public boolean edit(DashboardUserInfo dashboardUserInfo) {
        if (dashboardUserService.findById(dashboardUserInfo.getSeqUserId()).isEmpty()) {
            return false;
        }
        dashboardUserService.updateSelectiveById(dashboardUserInfo);
        return true;
    }
}
