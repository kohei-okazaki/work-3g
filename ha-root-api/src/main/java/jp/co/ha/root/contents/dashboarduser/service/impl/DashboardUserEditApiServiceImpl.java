package jp.co.ha.root.contents.dashboarduser.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.dashboarduser.service.DashboardUserEditService;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.db.entity.DashboardUserInfo;
import jp.co.ha.root.contents.dashboarduser.request.DashboardUserEditApiRequest;
import jp.co.ha.root.contents.dashboarduser.service.DashboardUserEditApiService;

/**
 * 一般利用者の編集内容の変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class DashboardUserEditApiServiceImpl implements DashboardUserEditApiService {

    /** 一般利用者の編集 */
    private final DashboardUserEditService dashboardUserEditService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param dashboardUserEditService
     *     一般利用者の編集
     */
    public DashboardUserEditApiServiceImpl(DashboardUserEditService dashboardUserEditService) {
        this.dashboardUserEditService = dashboardUserEditService;
    }

    @Override
    public boolean edit(Long seqUserId, DashboardUserEditApiRequest request) {
        DashboardUserInfo dashboardUserInfo = new DashboardUserInfo();
        BeanUtil.copy(request, dashboardUserInfo);
        dashboardUserInfo.setSeqUserId(seqUserId);
        return dashboardUserEditService.edit(dashboardUserInfo);
    }
}
