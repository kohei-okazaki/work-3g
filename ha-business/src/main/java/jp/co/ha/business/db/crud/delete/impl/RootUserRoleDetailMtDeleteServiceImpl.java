package jp.co.ha.business.db.crud.delete.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.delete.RootUserRoleDetailMtDeleteService;
import jp.co.ha.common.db.annotation.Delete;
import jp.co.ha.db.mapper.RootUserRoleDetailMtMapper;

/**
 * 管理者サイトユーザ権限詳細マスタ削除サービス実装クラス
 *
 * @version 1.0.0
 */
@Service
public class RootUserRoleDetailMtDeleteServiceImpl
        implements RootUserRoleDetailMtDeleteService {

    /** 管理者サイトユーザ権限詳細マスタMapper */
    private final RootUserRoleDetailMtMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     管理者サイトユーザ権限詳細マスタMapper
     */
    RootUserRoleDetailMtDeleteServiceImpl(RootUserRoleDetailMtMapper mapper) {
        this.mapper = mapper;
    }

    @Delete
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteByUser(Long seqRootUserRoleMngMtId) {
        if (seqRootUserRoleMngMtId == null) {
            throw new IllegalArgumentException("権限管理IDは必須です");
        }
        mapper.deleteByRoleManagementId(seqRootUserRoleMngMtId);
    }

}
