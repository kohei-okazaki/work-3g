package jp.co.ha.business.db.crud.read.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.read.BatchJobSearchService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.db.entity.custom.CustomJobData;
import jp.co.ha.db.mapper.BatchJobExecutionMapper;

/**
 * Batch起動履歴検索サービス実装クラス
 * 
 * @version 1.0.0
 */
@Service
public class BatchJobSearchServiceImpl implements BatchJobSearchService {

    /** Batch起動履歴Mapper */
    private final BatchJobExecutionMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     Batch起動履歴Mapper
     */
    public BatchJobSearchServiceImpl(BatchJobExecutionMapper mapper) {
        this.mapper = mapper;
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public List<CustomJobData> findAll(SelectOption selectOption) {
        return mapper.selectPageable(selectOption.getPageable());
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public long count() {
        return mapper.count();
    }

}
