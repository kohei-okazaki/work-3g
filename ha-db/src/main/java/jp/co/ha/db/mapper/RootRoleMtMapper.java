package jp.co.ha.db.mapper;

import java.util.List;

import jp.co.ha.db.entity.RootRoleMt;
import jp.co.ha.db.entity.RootRoleMtExample;

/**
 * 管理者権限マスタの検索を行う。
 *
 * @version 1.0.0
 */
public interface RootRoleMtMapper {

    /**
     * 条件に合う行を取得する。
     *
     * @param example
     *     対象行の条件
     * @return 検索結果
     */
    List<RootRoleMt> selectByExample(RootRoleMtExample example);
}
