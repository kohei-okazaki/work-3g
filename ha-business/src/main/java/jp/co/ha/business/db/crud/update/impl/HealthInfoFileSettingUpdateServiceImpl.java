package jp.co.ha.business.db.crud.update.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.update.HealthInfoFileSettingUpdateService;
import jp.co.ha.common.db.annotation.Update;
import jp.co.ha.db.entity.HealthInfoFileSetting;
import jp.co.ha.db.mapper.HealthInfoFileSettingMapper;

/**
 * 健康情報ファイル設定情報更新サービス実装クラス
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoFileSettingUpdateServiceImpl
        implements HealthInfoFileSettingUpdateService {

    /** 健康情報ファイル設定情報Mapper */
    private final HealthInfoFileSettingMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     健康情報ファイル設定情報Mapper
     */
    HealthInfoFileSettingUpdateServiceImpl(HealthInfoFileSettingMapper mapper) {
        this.mapper = mapper;
    }

    @Update
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HealthInfoFileSetting entity) {
        mapper.updateByPrimaryKey(entity);
    }

}
