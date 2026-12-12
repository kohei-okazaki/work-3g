package jp.co.ha.business.db.crud.read.impl;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.read.RootLoginInfoSearchService;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.db.entity.RootLoginInfoExample;
import jp.co.ha.db.entity.custom.CompositeRootUserInfo;
import jp.co.ha.db.mapper.RootLoginInfoMapper;
import jp.co.ha.db.mapper.custom.CompositeRootUserInfoMapper;

/**
 * 管理者サイトユーザログイン情報検索サービス実装クラス
 *
 * @version 1.0.0
 */
@Service
public class RootLoginInfoSearchServiceImpl implements RootLoginInfoSearchService {

    /** 管理者サイトユーザログイン情報Mapper */
    private final RootLoginInfoMapper mapper;
    /** 管理者サイトユーザテーブルの複合Mapper */
    private final CompositeRootUserInfoMapper compositeMapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     管理者サイトユーザログイン情報Mapper
     * @param compositeMapper
     *     管理者サイトユーザテーブルの複合Mapper
     */
    RootLoginInfoSearchServiceImpl(RootLoginInfoMapper mapper,
            CompositeRootUserInfoMapper compositeMapper) {
        this.mapper = mapper;
        this.compositeMapper = compositeMapper;
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public Optional<RootLoginInfo> findById(Long seqLoginId) {

        if (seqLoginId == null) {
            return Optional.empty();
        }
        RootLoginInfoExample example = new RootLoginInfoExample();
        example.createCriteria()
                .andSeqRootLoginInfoIdEqualTo(seqLoginId)
                .andDeleteFlagEqualTo(false);
        return mapper.selectByExample(example).stream().findFirst();
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public List<CompositeRootUserInfo> findCompositeUserById(Long seqLoginId) {
        return compositeMapper.selectBySeqRootLoginInfoId(seqLoginId);
    }

}
