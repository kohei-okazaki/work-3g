package jp.co.ha.business.db.crud;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.common.db.annotation.Insert;
import jp.co.ha.common.db.annotation.Update;
import jp.co.ha.db.entity.HealthInfoFileSetting;
import jp.co.ha.db.mapper.HealthInfoFileSettingMapper;

/**
 * 健康情報の出力設定の書き込みを担当する。
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoFileSettingWriteService {

    /** 健康情報ファイル設定Mappper */
    private final HealthInfoFileSettingMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     健康情報ファイル設定Mappper
     */
    HealthInfoFileSettingWriteService(HealthInfoFileSettingMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * 健康情報ファイル設定を登録する
     *
     * @param entity
     *     健康情報ファイル設定
     */
    @Insert
    @Transactional(rollbackFor = Exception.class)
    public void create(HealthInfoFileSetting entity) {
        mapper.insert(entity);
    }

    /**
     * 指定した健康情報ファイル設定を更新する
     *
     * @param entity
     *     健康情報ファイル設定
     */
    @Update
    @Transactional(rollbackFor = Exception.class)
    public void update(HealthInfoFileSetting entity) {
        mapper.updateByPrimaryKey(entity);
    }
}
