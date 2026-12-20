package jp.co.ha.root.contents.appuser.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.appuser.service.AppUserMaintenanceService;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.db.entity.DashboardUserInfo;
import jp.co.ha.root.contents.appuser.request.AppUserEditApiRequest;
import jp.co.ha.root.contents.appuser.service.AppUserEditApiService;

/**
 * 一般利用者の編集内容の変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class AppUserEditApiServiceImpl implements AppUserEditApiService {

    /** 一般利用者の編集 */
    private final AppUserMaintenanceService appUserMaintenanceService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param appUserMaintenanceService
     *     一般利用者の編集
     */
    public AppUserEditApiServiceImpl(AppUserMaintenanceService appUserMaintenanceService) {
        this.appUserMaintenanceService = appUserMaintenanceService;
    }

    @Override
    public boolean edit(Long seqUserId, AppUserEditApiRequest request) {
        DashboardUserInfo entity = new DashboardUserInfo();
        BeanUtil.copy(request, entity);
        entity.setSeqUserId(seqUserId);
        return appUserMaintenanceService.edit(entity);
    }
}
