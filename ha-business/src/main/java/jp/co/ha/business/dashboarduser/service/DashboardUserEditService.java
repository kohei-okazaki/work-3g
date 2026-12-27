package jp.co.ha.business.dashboarduser.service;

import org.springframework.stereotype.Service;

import jp.co.ha.business.user.service.DashboardUserService;
import jp.co.ha.db.entity.DashboardUserInfo;

/**
 * 管理者による一般利用者の編集。
 *
 * @version 1.0.0
 */
@Service
public class DashboardUserEditService {

    /** 編集対象の利用者を確認し、変更内容を保存するコンポーネント */
    private final DashboardUserService dashboardUserService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param dashboardUserService
     *     編集対象の利用者を確認し、変更内容を保存するコンポーネント
     */
    public DashboardUserEditService(DashboardUserService dashboardUserService) {
        this.dashboardUserService = dashboardUserService;
    }

    /**
     * 登録済みの利用者のみ管理者の編集を反映する。
     *
     * @param dashboardUserInfo
     *     更新内容
     * @return 利用者が存在した場合は true
     */
    public boolean edit(DashboardUserInfo dashboardUserInfo) {
        if (dashboardUserService.findById(dashboardUserInfo.getSeqUserId()).isEmpty()) {
            return false;
        }
        dashboardUserService.updateSelectiveById(dashboardUserInfo);
        return true;
    }
}
