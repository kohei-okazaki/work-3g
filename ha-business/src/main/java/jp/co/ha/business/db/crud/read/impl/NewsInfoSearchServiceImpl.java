package jp.co.ha.business.db.crud.read.impl;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.read.NewsInfoSearchService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.db.entity.NewsInfo;
import jp.co.ha.db.mapper.NewsInfoMapper;

/**
 * お知らせ情報検索サービス実装クラス
 *
 * @version 1.0.0
 */
@Service
public class NewsInfoSearchServiceImpl implements NewsInfoSearchService {

    /** お知らせ情報Mapper */
    private final NewsInfoMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     お知らせ情報Mapper
     */
    NewsInfoSearchServiceImpl(NewsInfoMapper mapper) {
        this.mapper = mapper;
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public List<NewsInfo> findAll(SelectOption selectOption) {
        return mapper.findActive(selectOption);
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public long countBySeqNewsInfoId(Long seqNewsInfoId) {
        return mapper.countActive(seqNewsInfoId);
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public Optional<NewsInfo> findById(Long seqNewsInfoId) {
        if (seqNewsInfoId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(mapper.findActiveById(seqNewsInfoId));
    }

}
