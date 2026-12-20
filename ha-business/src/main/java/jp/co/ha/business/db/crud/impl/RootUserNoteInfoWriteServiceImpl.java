package jp.co.ha.business.db.crud.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.RootUserNoteInfoWriteService;
import jp.co.ha.common.db.annotation.Insert;
import jp.co.ha.common.db.annotation.Update;
import jp.co.ha.db.entity.RootUserNoteInfo;
import jp.co.ha.db.mapper.RootUserNoteInfoMapper;

/**
 * 管理者ノートの書き込みを担当する。
 *
 * @version 1.0.0
 */
@Service
public class RootUserNoteInfoWriteServiceImpl implements RootUserNoteInfoWriteService {

    /** 管理者サイトユーザメモ情報Mapper */
    private final RootUserNoteInfoMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     管理者サイトユーザメモ情報Mapper
     */
    RootUserNoteInfoWriteServiceImpl(RootUserNoteInfoMapper mapper) {
        this.mapper = mapper;
    }

    @Insert
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(RootUserNoteInfo entity) {
        mapper.insert(entity);
    }

    @Update
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateById(RootUserNoteInfo entity) {
        mapper.updateByPrimaryKeySelective(entity);
    }
}
