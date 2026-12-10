package jp.co.ha.business.db.crud.update.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.update.RootLoginInfoUpdateService;
import jp.co.ha.common.db.annotation.Update;
import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.db.entity.RootLoginInfoExample;
import jp.co.ha.db.mapper.RootLoginInfoMapper;

/**
 * 管理者サイトユーザログイン情報更新サービス実装クラス
 *
 * @version 1.0.0
 */
@Service
public class RootLoginInfoUpdateServiceImpl implements RootLoginInfoUpdateService {

    /** 管理者サイトユーザログイン情報Mapper */
    private final RootLoginInfoMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     管理者サイトユーザログイン情報Mapper
     */
    RootLoginInfoUpdateServiceImpl(RootLoginInfoMapper mapper) {
        this.mapper = mapper;
    }

    @Update
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(RootLoginInfo entity) {
        RootLoginInfoExample example = new RootLoginInfoExample();
        RootLoginInfoExample.Criteria criteria = example.createCriteria();

        // 管理者サイトログインID
        criteria.andSeqRootLoginInfoIdEqualTo(entity.getSeqRootLoginInfoId());

        mapper.updateByExampleSelective(entity, example);
    }

}
