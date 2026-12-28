package jp.co.ha.business.db.crud;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.cache.BmiRangeMtCacheComponent;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.db.entity.BmiRangeMt;
import jp.co.ha.db.mapper.BmiRangeMtMapper;

/**
 * BMI範囲マスタ検索サービス
 *
 * @version 1.0.0
 */
@Service
public class BmiRangeMtSearchService {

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
    BmiRangeMtSearchService(BmiRangeMtMapper mapper,
            BmiRangeMtCacheComponent bmiRangeMtCacheComponent) {
        this.mapper = mapper;
        this.bmiRangeMtCacheComponent = bmiRangeMtCacheComponent;
    }

    /**
     * BMI範囲マスタIDからBMI範囲マスタを検索する
     *
     * @param seqBmiRangeMtId
     *     BMI範囲マスタID
     * @return 指定したBMI範囲マスタIDに対応するBMI範囲の定義。見つからない場合は空
     */
    @Select
    @Transactional(readOnly = true)
    public Optional<BmiRangeMt> findById(Long seqBmiRangeMtId) {
        return this.findAll().stream()
                .filter(e -> e.getSeqBmiRangeMtId().equals(seqBmiRangeMtId))
                .findFirst();
    }

    /**
     * BMI範囲マスタを全件検索する
     *
     * @return BMI範囲マスタリスト
     */
    @Select
    @Transactional(readOnly = true)
    public List<BmiRangeMt> findAll() {
        return bmiRangeMtCacheComponent.get(mapper::findActive);
    }

}
