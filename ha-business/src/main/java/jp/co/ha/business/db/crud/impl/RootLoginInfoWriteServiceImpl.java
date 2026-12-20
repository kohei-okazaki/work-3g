package jp.co.ha.business.db.crud.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.RootLoginInfoWriteService;
import jp.co.ha.common.db.annotation.Insert;
import jp.co.ha.common.db.annotation.Update;
import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.db.mapper.RootLoginInfoMapper;

/**
 * 管理者ログイン情報の書き込みを担当する。
 *
 * @version 1.0.0
 */
@Service
public class RootLoginInfoWriteServiceImpl implements RootLoginInfoWriteService {

    /** 管理者サイトユーザログイン情報Mapper */
    private final RootLoginInfoMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     管理者サイトユーザログイン情報Mapper
     */
    RootLoginInfoWriteServiceImpl(RootLoginInfoMapper mapper) {
        this.mapper = mapper;
    }

    @Insert
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(RootLoginInfo entity) {
        mapper.insert(entity);
    }

    @Update
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(RootLoginInfo entity) {
        if (entity == null || entity.getSeqRootLoginInfoId() == null) {
            throw new IllegalArgumentException("更新対象の主キーは必須です");
        }
        mapper.updateByPrimaryKeySelective(entity);
    }
}
