package jp.co.ha.business.db.crud.create.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.create.HealthInfoFileSettingCreateService;
import jp.co.ha.common.db.annotation.Insert;
import jp.co.ha.db.entity.HealthInfoFileSetting;
import jp.co.ha.db.mapper.HealthInfoFileSettingMapper;

/**
 * 健康情報ファイル設定作成サービスインターフェース実装クラス
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoFileSettingCreateServiceImpl
        implements HealthInfoFileSettingCreateService {

    /** 健康情報ファイル設定Mappper */
    private final HealthInfoFileSettingMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     健康情報ファイル設定Mappper
     */
    HealthInfoFileSettingCreateServiceImpl(HealthInfoFileSettingMapper mapper) {
        this.mapper = mapper;
    }

    @Insert
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(HealthInfoFileSetting entity) {
        mapper.insert(entity);
    }
}
