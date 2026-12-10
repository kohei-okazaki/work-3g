package jp.co.ha.business.db.crud.read.impl;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.cache.BmiRangeMtCacheComponent;
import jp.co.ha.business.db.crud.read.BmiRangeMtSearchService;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.db.entity.BmiRangeMt;
import jp.co.ha.db.entity.BmiRangeMtExample;
import jp.co.ha.db.mapper.BmiRangeMtMapper;

/**
 * BMI範囲マスタ検索サービス実装クラス
 *
 * @version 1.0.0
 */
@Service
// @CacheConfig(cacheNames = "bmiRangeMt")
public class BmiRangeMtSearchServiceImpl implements BmiRangeMtSearchService {

    /** BMI範囲マスタMapper */
    private final BmiRangeMtMapper mapper;
    /** BMI範囲マスタのキャッシュComponent */
    private final BmiRangeMtCacheComponent cacheComponent;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     BMI範囲マスタMapper
     * @param cacheComponent
     *     BMI範囲マスタのキャッシュComponent
     */
    BmiRangeMtSearchServiceImpl(BmiRangeMtMapper mapper,
            BmiRangeMtCacheComponent cacheComponent) {
        this.mapper = mapper;
        this.cacheComponent = cacheComponent;
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public Optional<BmiRangeMt> findById(Long seqBmiRangeMtId) {
        return this.findAll().stream()
                .filter(e -> e.getSeqBmiRangeMtId().equals(seqBmiRangeMtId))
                .findFirst();
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public List<BmiRangeMt> findAll() {
        return cacheComponent.get(() -> {
            BmiRangeMtExample example = new BmiRangeMtExample();
            example.createCriteria().andDeleteFlagEqualTo(false);
            return mapper.selectByExample(example);
        });
    }

}
