package jp.co.ha.business.db.crud;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.common.db.annotation.Delete;
import jp.co.ha.common.db.annotation.Insert;
import jp.co.ha.db.entity.RootUserRoleDetailMt;
import jp.co.ha.db.mapper.RootUserRoleDetailMtMapper;

/**
 * 管理者権限明細の書き込みを担当する。
 *
 * @version 1.0.0
 */
@Service
public class RootUserRoleDetailMtWriteService {

    /** 管理者サイトユーザ権限詳細マスタMapper */
    private final RootUserRoleDetailMtMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     管理者サイトユーザ権限詳細マスタMapper
     */
    RootUserRoleDetailMtWriteService(RootUserRoleDetailMtMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * 管理者サイトユーザ権限詳細マスタを登録する
     *
     * @param entity
     *     管理者サイトユーザ権限詳細マスタ
     */
    @Insert
    @Transactional(rollbackFor = Exception.class)
    public void create(RootUserRoleDetailMt entity) {
        mapper.insert(entity);
    }

    /**
     * 指定した管理者サイトユーザ権限管理マスタIDに紐づく管理者サイトユーザ権限詳細マスタを削除する
     *
     * @param seqRootUserRoleMngMtId
     *     管理者サイトユーザ権限管理マスタID
     * @throws IllegalArgumentException
     *     権限管理IDが未指定の場合
     */
    @Delete
    @Transactional(rollbackFor = Exception.class)
    public void deleteByRoleManagementId(Long seqRootUserRoleMngMtId) {
        if (seqRootUserRoleMngMtId == null) {
            throw new IllegalArgumentException("権限管理IDは必須です");
        }
        mapper.deleteByRoleManagementId(seqRootUserRoleMngMtId);
    }
}
