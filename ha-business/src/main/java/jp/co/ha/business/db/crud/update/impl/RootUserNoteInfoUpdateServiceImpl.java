package jp.co.ha.business.db.crud.update.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.update.RootUserNoteInfoUpdateService;
import jp.co.ha.common.db.annotation.Update;
import jp.co.ha.db.entity.RootUserNoteInfo;
import jp.co.ha.db.mapper.RootUserNoteInfoMapper;

/**
 * 管理者サイトユーザメモ情報更新サービス実装クラス
 *
 * @version 1.0.0
 */
@Service
public class RootUserNoteInfoUpdateServiceImpl implements RootUserNoteInfoUpdateService {

    /** 管理者サイトユーザメモ情報Mapper */
    private final RootUserNoteInfoMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     管理者サイトユーザメモ情報Mapper
     */
    RootUserNoteInfoUpdateServiceImpl(RootUserNoteInfoMapper mapper) {
        this.mapper = mapper;
    }

    @Update
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateById(RootUserNoteInfo entity) {
        mapper.updateByPrimaryKeySelective(entity);
    }

}
