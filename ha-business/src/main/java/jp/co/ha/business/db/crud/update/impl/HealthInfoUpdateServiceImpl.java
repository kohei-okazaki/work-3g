package jp.co.ha.business.db.crud.update.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.update.HealthInfoUpdateService;
import jp.co.ha.common.db.annotation.Update;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.mapper.HealthInfoMapper;

/**
 * 健康情報更新サービス実装クラス
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoUpdateServiceImpl implements HealthInfoUpdateService {

    /** 健康情報Mapper */
    private final HealthInfoMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     健康情報Mapper
     */
    HealthInfoUpdateServiceImpl(HealthInfoMapper mapper) {
        this.mapper = mapper;
    }

    @Update
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HealthInfo entity) {
        if (entity == null || entity.getSeqHealthInfoId() == null) {
            throw new IllegalArgumentException("更新対象の主キーは必須です");
        }
        mapper.updateByPrimaryKeySelective(entity);
    }

}
