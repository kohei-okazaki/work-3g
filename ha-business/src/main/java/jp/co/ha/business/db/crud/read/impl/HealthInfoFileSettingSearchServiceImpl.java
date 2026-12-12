package jp.co.ha.business.db.crud.read.impl;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.read.HealthInfoFileSettingSearchService;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.db.entity.HealthInfoFileSetting;
import jp.co.ha.db.entity.HealthInfoFileSettingKey;
import jp.co.ha.db.mapper.HealthInfoFileSettingMapper;

/**
 * 健康情報ファイル設定検索サービス実装クラス
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoFileSettingSearchServiceImpl
        implements HealthInfoFileSettingSearchService {

    /** 健康情報ファイル設定情報Mapper */
    private final HealthInfoFileSettingMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     健康情報ファイル設定情報Mapper
     */
    HealthInfoFileSettingSearchServiceImpl(HealthInfoFileSettingMapper mapper) {
        this.mapper = mapper;
    }

    @Select
    @Override
    @Transactional(readOnly = true)
    public Optional<HealthInfoFileSetting> findById(Long seqUserId) {
        HealthInfoFileSettingKey key = new HealthInfoFileSettingKey();
        key.setSeqUserId(seqUserId);
        return Optional.ofNullable(mapper.selectByPrimaryKey(key));
    }

}
