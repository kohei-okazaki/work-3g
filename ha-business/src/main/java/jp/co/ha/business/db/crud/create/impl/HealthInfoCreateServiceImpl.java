package jp.co.ha.business.db.crud.create.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.create.HealthInfoCreateService;
import jp.co.ha.common.db.annotation.Insert;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.mapper.HealthInfoMapper;

/**
 * 健康情報作成サービスインターフェース実装クラス
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoCreateServiceImpl implements HealthInfoCreateService {

    /** 健康情報Mapper */
    private final HealthInfoMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     健康情報Mapper
     */
    HealthInfoCreateServiceImpl(HealthInfoMapper mapper) {
        this.mapper = mapper;
    }

    @Insert
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(HealthInfo entity) {
        mapper.insert(entity);
    }

    @Insert
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(List<HealthInfo> entityList) {
        entityList.stream().forEach(e -> mapper.insert(e));
    }
}
