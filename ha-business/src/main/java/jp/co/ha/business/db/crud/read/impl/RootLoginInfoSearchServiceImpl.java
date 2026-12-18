package jp.co.ha.business.db.crud.read.impl;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.read.RootLoginInfoSearchService;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.db.entity.custom.CompositeRootUserInfo;
import jp.co.ha.db.mapper.RootLoginInfoMapper;

/**
 * 管理者サイトユーザログイン情報検索サービス実装クラス
 *
 * @version 1.0.0
 */
@Service
public class RootLoginInfoSearchServiceImpl implements RootLoginInfoSearchService {

    /** 管理者サイトユーザログイン情報Mapper */
    private final RootLoginInfoMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     管理者サイトユーザログイン情報Mapper
     */
    RootLoginInfoSearchServiceImpl(RootLoginInfoMapper mapper) {
        this.mapper = mapper;
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public Optional<RootLoginInfo> findById(Long seqLoginId) {

        if (seqLoginId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(mapper.findActiveById(seqLoginId));
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public List<CompositeRootUserInfo> findCompositeUserById(Long seqLoginId) {
        return mapper.findActiveWithRoles(seqLoginId);
    }

}
