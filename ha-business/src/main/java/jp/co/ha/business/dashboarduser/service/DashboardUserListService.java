package jp.co.ha.business.dashboarduser.service;

import java.util.List;

import org.springframework.stereotype.Service;

import jp.co.ha.business.db.crud.DashboardUserInfoSearchService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.db.dto.CompositeUser;

/**
 * 管理者向け利用者一覧の検索。
 *
 * @version 1.0.0
 */
@Service
public class DashboardUserListService {

    /** 利用者検索 */
    private final DashboardUserInfoSearchService dashboardUserInfoSearchService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param dashboardUserInfoSearchService
     *     利用者検索
     */
    public DashboardUserListService(DashboardUserInfoSearchService dashboardUserInfoSearchService) {
        this.dashboardUserInfoSearchService = dashboardUserInfoSearchService;
    }

    /**
     * 対象利用者を取得する。
     *
     * @param option
     *     並び順と取得範囲
     * @return 利用者一覧
     */
    public List<CompositeUser> findAll(SelectOption option) {
        return dashboardUserInfoSearchService.findAll(option);
    }

    /**
     * 一覧の件数を求める。
     *
     * @return 対象件数
     */
    public long count() {
        return dashboardUserInfoSearchService.countBySeqUserId(null);
    }
}
