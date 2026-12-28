package jp.co.ha.business.db.crud;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.common.db.annotation.Insert;
import jp.co.ha.db.entity.ApiLog;
import jp.co.ha.db.mapper.ApiLogMapper;

/**
 * API通信ログ作成サービス
 *
 * @version 1.0.0
 */
@Service
public class ApiLogCreateService {

    /** API通信ログMapper */
    private final ApiLogMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     API通信ログMapper
     */
    ApiLogCreateService(ApiLogMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * API通信ログを登録する
     *
     * @param entity
     *     API通信ログ
     */
    @Insert
    @Transactional(rollbackFor = Exception.class)
    public void create(ApiLog entity) {
        mapper.insert(entity);
    }

}
