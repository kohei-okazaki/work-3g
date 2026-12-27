package jp.co.ha.business.db.crud;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.common.db.annotation.Insert;
import jp.co.ha.common.db.annotation.Update;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.mapper.HealthInfoMapper;

/**
 * 健康情報の書き込みを担当する。
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoWriteService {

    /** 健康情報Mapper */
    private final HealthInfoMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     健康情報Mapper
     */
    HealthInfoWriteService(HealthInfoMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * 健康情報を登録する
     *
     * @param entity
     *     健康情報
     */
    @Insert
    @Transactional(rollbackFor = Exception.class)
    public void create(HealthInfo entity) {
        mapper.insert(entity);
    }

    /**
     * 健康情報リストを登録する
     *
     * @param entityList
     *     健康情報リスト
     */
    @Insert
    @Transactional(rollbackFor = Exception.class)
    public void create(List<HealthInfo> entityList) {
        entityList.stream().forEach(e -> mapper.insert(e));
    }

    /**
     * 健康情報を更新する
     *
     * @param entity
     *     健康情報
     * @throws IllegalArgumentException
     *     更新対象の主キーが未指定の場合
     */
    @Update
    @Transactional(rollbackFor = Exception.class)
    public void update(HealthInfo entity) {
        if (entity == null || entity.getSeqHealthInfoId() == null) {
            throw new IllegalArgumentException("更新対象の主キーは必須です");
        }
        mapper.updateByPrimaryKeySelective(entity);
    }
}
