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
    /** 元記録と同時に分析結果を失効させる処理 */
    private final AiHealthInvalidationService invalidationService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param invalidationService
     *     元記録変更に伴う分析の失効
     * @param mapper
     *     健康情報Mapper
     */
    HealthInfoWriteService(AiHealthInvalidationService invalidationService,
            HealthInfoMapper mapper) {
        this.invalidationService = invalidationService;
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
        invalidationService.measurement(entity);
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
        for (var entity : entityList) {
            mapper.insert(entity);
            invalidationService.measurement(entity);
        }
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
        var previous = mapper.lockMeasurement(entity);
        if (mapper.updateByPrimaryKeySelective(entity) == 1 && previous != null) {
            var before = previous.getHealthInfoRegDate().toLocalDate();
            var after = entity.getHealthInfoRegDate();
            invalidationService.changed(previous.getSeqUserId(), after == null ? before : after.toLocalDate(), before);
        }
    }
}
