package jp.co.ha.business.db.crud.impl;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.cache.BmiRangeMtCacheComponent;
import jp.co.ha.business.db.crud.BmiRangeMtSearchService;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.db.entity.BmiRangeMt;
import jp.co.ha.db.mapper.BmiRangeMtMapper;

/**
 * BMI範囲マスタ検索サービス実装クラス
 *
 * @version 1.0.0
 */
@Service
public class BmiRangeMtSearchServiceImpl implements BmiRangeMtSearchService {

    /** BMI範囲マスタMapper */
    private final BmiRangeMtMapper mapper;
    /** BMI範囲マスタのキャッシュComponent */
    private final BmiRangeMtCacheComponent bmiRangeMtCacheComponent;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     BMI範囲マスタMapper
     * @param bmiRangeMtCacheComponent
     *     BMI範囲マスタのキャッシュComponent
     */
    BmiRangeMtSearchServiceImpl(BmiRangeMtMapper mapper,
            BmiRangeMtCacheComponent bmiRangeMtCacheComponent) {
        this.mapper = mapper;
        this.bmiRangeMtCacheComponent = bmiRangeMtCacheComponent;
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
        return bmiRangeMtCacheComponent.get(mapper::findActive);
    }

}
