package jp.co.ha.business.db.crud;

import jp.co.ha.db.entity.RootUserRoleDetailMt;

/**
 * 管理者権限明細の書き込みを定義する。
 *
 * @version 1.0.0
 */
public interface RootUserRoleDetailMtWriteService {

    /**
     * 管理者サイトユーザ権限詳細マスタを登録する
     *
     * @param entity
     *     管理者サイトユーザ権限詳細マスタ
     */
    void create(RootUserRoleDetailMt entity);

    /**
     * 指定した管理者サイトユーザ権限管理マスタIDに紐づく管理者サイトユーザ権限詳細マスタを削除する
     *
     * @param seqRootUserRoleMngMtId
     *     管理者サイトユーザ権限管理マスタID
     */
    void deleteByRoleManagementId(Long seqRootUserRoleMngMtId);
}
