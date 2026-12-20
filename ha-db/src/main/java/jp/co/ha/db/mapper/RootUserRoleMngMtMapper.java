package jp.co.ha.db.mapper;

import jp.co.ha.db.entity.RootUserRoleMngMt;

/**
 * 管理者権限管理マスタの登録を行う。
 *
 * @version 1.0.0
 */
public interface RootUserRoleMngMtMapper {

    /**
     * 全列を指定して登録し、DBが採番した主キーをrowのseqRootUserRoleMngMtIdに書き戻す。
     *
     * @param row
     *     登録する行
     * @return 登録件数
     */
    int insert(RootUserRoleMngMt row);
}
