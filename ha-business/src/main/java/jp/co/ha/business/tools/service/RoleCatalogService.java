package jp.co.ha.business.tools.service;

import java.util.List;

import jp.co.ha.db.entity.RootRoleMt;

/**
 * 管理者に割り当てられる権限の照会。
 *
 * @version 1.0.0
 */
public interface RoleCatalogService {

    /**
     * 権限を取得する。
     *
     * @return 権限一覧
     */
    List<RootRoleMt> findAll();
}
