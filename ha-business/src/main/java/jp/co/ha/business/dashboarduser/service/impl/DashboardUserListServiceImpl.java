package jp.co.ha.business.dashboarduser.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;

import jp.co.ha.business.dashboarduser.service.DashboardUserListService;
import jp.co.ha.business.db.crud.DashboardUserInfoSearchService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.db.dto.CompositeUser;

/**
 * 管理者向け利用者一覧の検索の実装。
 *
 * @version 1.0.0
 */
@Service
public class DashboardUserListServiceImpl implements DashboardUserListService {

    /** 利用者検索 */
    private final DashboardUserInfoSearchService dashboardUserInfoSearchService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param dashboardUserInfoSearchService
     *     利用者検索
     */
    public DashboardUserListServiceImpl(DashboardUserInfoSearchService dashboardUserInfoSearchService) {
        this.dashboardUserInfoSearchService = dashboardUserInfoSearchService;
    }

    @Override
    public List<CompositeUser> findAll(SelectOption option) {
        return dashboardUserInfoSearchService.findAll(option);
    }

    @Override
    public long count() {
        return dashboardUserInfoSearchService.countBySeqUserId(null);
    }
}
