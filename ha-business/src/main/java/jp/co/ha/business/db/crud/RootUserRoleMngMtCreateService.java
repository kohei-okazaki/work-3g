package jp.co.ha.business.db.crud;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.common.db.annotation.Insert;
import jp.co.ha.db.entity.RootUserRoleMngMt;
import jp.co.ha.db.mapper.RootUserRoleMngMtMapper;

/**
 * 管理者サイトユーザ権限管理マスタ作成サービス
 *
 * @version 1.0.0
 */
@Service
public class RootUserRoleMngMtCreateService {

    /** 管理者サイトユーザ権限管理マスタMapper */
    private final RootUserRoleMngMtMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     管理者サイトユーザ権限管理マスタMapper
     */
    RootUserRoleMngMtCreateService(RootUserRoleMngMtMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * 管理者サイトユーザ権限管理マスタを登録する
     *
     * @param entity
     *     管理者サイトユーザ権限管理マスタ
     */
    @Insert
    @Transactional(rollbackFor = Exception.class)
    public void create(RootUserRoleMngMt entity) {
        mapper.insert(entity);
    }

}
