package jp.co.ha.business.db.crud.read.impl;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.read.RootUserNoteInfoSearchService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.db.entity.RootUserNoteInfo;
import jp.co.ha.db.entity.RootUserNoteInfoExample;
import jp.co.ha.db.mapper.RootUserNoteInfoMapper;

/**
 * 管理者サイトユーザメモ情報検索サービス実装クラス
 *
 * @version 1.0.0
 */
@Service
public class RootUserNoteInfoSearchServiceImpl implements RootUserNoteInfoSearchService {

    /** 管理者サイトユーザメモ情報Mapper */
    private final RootUserNoteInfoMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     管理者サイトユーザメモ情報Mapper
     */
    RootUserNoteInfoSearchServiceImpl(RootUserNoteInfoMapper mapper) {
        this.mapper = mapper;
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public List<RootUserNoteInfo> findBySeqLoginId(Long seqLoginId,
            SelectOption selectOption) {

        RootUserNoteInfoExample example = new RootUserNoteInfoExample();
        example.setOrderByClause(selectOption.getOrderBy());
        example.setPageable(selectOption.getPageable());
        RootUserNoteInfoExample.Criteria criteria = example.createCriteria();

        // 管理者サイトログインID
        criteria.andSeqRootLoginInfoIdEqualTo(seqLoginId);
        // 削除フラグ
        criteria.andDeleteFlagEqualTo(false);

        return mapper.selectByExample(example);
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public Optional<RootUserNoteInfo> findById(Long seqRootUserNoteInfoId) {

        if (seqRootUserNoteInfoId == null) {
            return Optional.empty();
        }
        RootUserNoteInfoExample example = new RootUserNoteInfoExample();
        example.createCriteria()
                .andSeqRootUserNoteInfoIdEqualTo(seqRootUserNoteInfoId)
                .andDeleteFlagEqualTo(false);
        return mapper.selectByExample(example).stream().findFirst();
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public long countBySeqLoginId(Long seqLoginId) {

        RootUserNoteInfoExample example = new RootUserNoteInfoExample();
        RootUserNoteInfoExample.Criteria criteria = example.createCriteria();
        if (seqLoginId != null) {
            // 管理者サイトログインID
            criteria.andSeqRootLoginInfoIdEqualTo(seqLoginId);
        }
        criteria.andDeleteFlagEqualTo(false);
        return mapper.countByExample(example);
    }

}
