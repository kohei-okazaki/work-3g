package jp.co.ha.business.api.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.db.entity.ApiLog;
import jp.co.ha.db.mapper.ApiLogMapper;

/**
 * API通信ログ検索サービス
 *
 * @version 1.0.0
 */
@Service
public class ApiLogSearchService {

    /** API通信ログMapper */
    private final ApiLogMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     API通信ログMapper
     */
    ApiLogSearchService(ApiLogMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * API通信ログを検索する
     *
     * @param selectOption
     *     並び順や取得件数を指定する検索オプション
     * @return API通信ログのリスト
     */
    @Select
    @Transactional(readOnly = true)
    public List<ApiLog> findAll(SelectOption selectOption) {
        return mapper.findActive(selectOption);
    }

    /**
     * 指定されたAPI通信ログIDのAPI通信ログの件数を取得する
     *
     * @param seqApiLogId
     *     API通信ログID
     * @return API通信ログの件数
     */
    @Select
    @Transactional(readOnly = true)
    public long countBySeqApiLogId(Long seqApiLogId) {
        return mapper.countActive(seqApiLogId);
    }

}
