package jp.co.ha.business.db.crud;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.db.entity.HealthInfoFileSetting;
import jp.co.ha.db.mapper.HealthInfoFileSettingMapper;

/**
 * 健康情報ファイル設定検索サービス
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoFileSettingSearchService {

    /** 健康情報ファイル設定情報Mapper */
    private final HealthInfoFileSettingMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     健康情報ファイル設定情報Mapper
     */
    HealthInfoFileSettingSearchService(HealthInfoFileSettingMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * 健康情報ファイル設定を検索する
     *
     * @param seqUserId
     *     ユーザID
     * @return 健康情報ファイル設定
     */
    @Select
    @Transactional(readOnly = true)
    public Optional<HealthInfoFileSetting> findById(Long seqUserId) {
        return Optional.ofNullable(mapper.selectByPrimaryKey(seqUserId));
    }

}
