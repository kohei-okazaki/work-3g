package jp.co.ha.root.contents.dashboarduser.service;

import org.springframework.stereotype.Service;

import jp.co.ha.business.dashboarduser.service.DashboardUserEditService;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.db.entity.DashboardUserInfo;
import jp.co.ha.root.contents.dashboarduser.request.DashboardUserEditApiRequest;

/**
 * 一般利用者の編集内容の変換。
 *
 * @version 1.0.0
 */
@Service
public class DashboardUserEditApiService {

    /** 一般利用者の編集 */
    private final DashboardUserEditService dashboardUserEditService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param dashboardUserEditService
     *     一般利用者の編集
     */
    public DashboardUserEditApiService(DashboardUserEditService dashboardUserEditService) {
        this.dashboardUserEditService = dashboardUserEditService;
    }

    /**
     * 入力項目に一般利用者IDを付けて更新する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param request
     *     編集項目
     * @return 更新対象が存在する場合は true
     */
    public boolean edit(Long seqUserId, DashboardUserEditApiRequest request) {
        DashboardUserInfo dashboardUserInfo = new DashboardUserInfo();
        BeanUtil.copy(request, dashboardUserInfo);
        dashboardUserInfo.setSeqUserId(seqUserId);
        return dashboardUserEditService.edit(dashboardUserInfo);
    }
}
