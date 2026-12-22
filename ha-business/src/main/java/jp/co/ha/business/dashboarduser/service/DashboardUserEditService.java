package jp.co.ha.business.dashboarduser.service;

import jp.co.ha.db.entity.DashboardUserInfo;

/**
 * 管理者による一般利用者の編集。
 *
 * @version 1.0.0
 */
public interface DashboardUserEditService {

    /**
     * 登録済みの利用者のみ管理者の編集を反映する。
     *
     * @param dashboardUserInfo
     *     更新内容
     * @return 利用者が存在した場合は true
     */
    boolean edit(DashboardUserInfo dashboardUserInfo);
}
