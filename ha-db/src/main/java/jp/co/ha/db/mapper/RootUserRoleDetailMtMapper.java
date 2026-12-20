package jp.co.ha.db.mapper;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.entity.RootUserRoleDetailMt;

/**
 * 管理者権限詳細マスタの登録・削除を行う。
 *
 * @version 1.0.0
 */
public interface RootUserRoleDetailMtMapper {

    /**
     * 指定した管理者サイトユーザ権限管理マスタIDに属する明細を一括削除する。
     *
     * @param seqRootUserRoleMngMtId
     *     管理者サイトユーザ権限管理マスタID
     * @return 削除件数
     */
    int deleteByRoleManagementId(@Param("seqRootUserRoleMngMtId") long seqRootUserRoleMngMtId);

    /**
     * 全列を指定して登録する。
     *
     * @param row
     *     登録する行
     * @return 登録件数
     */
    int insert(RootUserRoleDetailMt row);
}
