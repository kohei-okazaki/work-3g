package jp.co.ha.root.contents.appuser.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.appuser.service.AppUserMaintenanceService;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.db.entity.User;
import jp.co.ha.root.contents.appuser.request.AppUserEditApiRequest;
import jp.co.ha.root.contents.appuser.service.AppUserEditService;

/**
 * 一般利用者の編集内容の変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class AppUserEditServiceImpl implements AppUserEditService {

    /** 一般利用者の編集 */
    private final AppUserMaintenanceService userComponent;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param userComponent
     *     一般利用者の編集
     */
    public AppUserEditServiceImpl(AppUserMaintenanceService userComponent) {
        this.userComponent = userComponent;
    }

    @Override
    public boolean edit(Long id, AppUserEditApiRequest request) {
        User entity = new User();
        BeanUtil.copy(request, entity);
        entity.setSeqUserId(id);
        return userComponent.edit(entity);
    }
}
