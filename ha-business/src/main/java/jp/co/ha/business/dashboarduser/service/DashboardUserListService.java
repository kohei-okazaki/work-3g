package jp.co.ha.business.dashboarduser.service;

import java.util.List;

import jp.co.ha.common.db.SelectOption;
import jp.co.ha.db.dto.CompositeUser;

/**
 * 管理者向け利用者一覧の検索。
 *
 * @version 1.0.0
 */
public interface DashboardUserListService {

    /**
     * 対象利用者を取得する。
     *
     * @param option
     *     並び順と取得範囲
     * @return 利用者一覧
     */
    List<CompositeUser> findAll(SelectOption option);

    /**
     * 一覧の件数を求める。
     *
     * @return 対象件数
     */
    long count();
}
