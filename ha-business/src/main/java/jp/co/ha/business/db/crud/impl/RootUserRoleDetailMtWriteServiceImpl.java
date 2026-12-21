package jp.co.ha.business.db.crud.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.RootUserRoleDetailMtWriteService;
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
public class RootUserRoleDetailMtWriteServiceImpl
        implements RootUserRoleDetailMtWriteService {

    /** 管理者サイトユーザ権限詳細マスタMapper */
    private final RootUserRoleDetailMtMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     管理者サイトユーザ権限詳細マスタMapper
     */
    RootUserRoleDetailMtWriteServiceImpl(RootUserRoleDetailMtMapper mapper) {
        this.mapper = mapper;
    }

    @Insert
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(RootUserRoleDetailMt entity) {
        mapper.insert(entity);
    }

    @Delete
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteByRoleManagementId(Long seqRootUserRoleMngMtId) {
        if (seqRootUserRoleMngMtId == null) {
            throw new IllegalArgumentException("権限管理IDは必須です");
        }
        mapper.deleteByRoleManagementId(seqRootUserRoleMngMtId);
    }
}
