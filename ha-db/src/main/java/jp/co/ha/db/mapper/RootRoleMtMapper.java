package jp.co.ha.db.mapper;

import java.util.List;

import jp.co.ha.db.entity.RootRoleMt;

/**
 * 管理者権限マスタの検索を行う。
 *
 * @version 1.0.0
 */
public interface RootRoleMtMapper {

    /**
     * 未削除の権限を取得する。
     *
     * @return 検索結果の一覧
     */
    List<RootRoleMt> findActive();
}
