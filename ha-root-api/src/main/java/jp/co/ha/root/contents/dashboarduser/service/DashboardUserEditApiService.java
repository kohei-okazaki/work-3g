package jp.co.ha.root.contents.dashboarduser.service;

import jp.co.ha.root.contents.dashboarduser.request.DashboardUserEditApiRequest;

/**
 * 一般利用者の編集内容の変換。
 *
 * @version 1.0.0
 */
public interface DashboardUserEditApiService {

    /**
     * 入力項目に一般利用者IDを付けて更新する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param request
     *     編集項目
     * @return 更新対象が存在する場合は true
     */
    boolean edit(Long seqUserId, DashboardUserEditApiRequest request);
}
