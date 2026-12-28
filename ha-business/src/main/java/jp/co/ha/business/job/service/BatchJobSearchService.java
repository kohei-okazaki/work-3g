package jp.co.ha.business.job.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.db.dto.CustomJobData;
import jp.co.ha.db.mapper.BatchJobExecutionMapper;

/**
 * Batch起動履歴検索サービス
 * 
 * @version 1.0.0
 */
@Service
public class BatchJobSearchService {

    /** Batch起動履歴Mapper */
    private final BatchJobExecutionMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     Batch起動履歴Mapper
     */
    public BatchJobSearchService(BatchJobExecutionMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * Batch起動履歴を検索する
     *
     * @param selectOption
     *     並び順や取得件数を指定する検索オプション
     * @return Batch起動履歴のリスト
     */
    @Select
    @Transactional(readOnly = true)
    public List<CustomJobData> findAll(SelectOption selectOption) {
        return mapper.selectPageable(selectOption.getPageable());
    }

    /**
     * Batch起動履歴の合計件数を取得
     *
     * @return 件数
     */
    @Select
    @Transactional(readOnly = true)
    public long count() {
        return mapper.count();
    }

}
