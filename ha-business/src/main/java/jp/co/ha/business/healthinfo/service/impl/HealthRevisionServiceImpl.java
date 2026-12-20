package jp.co.ha.business.healthinfo.service.impl;

import java.math.BigDecimal;

import org.springframework.stereotype.Service;

import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.db.crud.HealthInfoSearchService;
import jp.co.ha.business.db.crud.HealthInfoWriteService;
import jp.co.ha.business.healthinfo.calculator.HealthMeasurementCalculator;
import jp.co.ha.business.healthinfo.service.HealthRevisionService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.entity.HealthInfo;

/**
 * 管理者による健康情報の再計算と更新の実装。
 *
 * @version 1.0.0
 */
@Service
public class HealthRevisionServiceImpl implements HealthRevisionService {

    /** 通信ログの採番 */
    private final ApiLogComponent logs;
    /** 基礎指標の計算 */
    private final HealthMeasurementCalculator calculator;
    /** 所有者の確認 */
    private final HealthInfoSearchService search;
    /** 計算済みの健康情報の更新 */
    private final HealthInfoWriteService updates;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param logs
     *     通信ログの採番
     * @param calculator
     *     基礎指標の計算
     * @param search
     *     所有者の確認
     * @param updates
     *     計算済みの健康情報の更新
     */
    public HealthRevisionServiceImpl(ApiLogComponent logs,
            HealthMeasurementCalculator calculator,
            HealthInfoSearchService search,
            HealthInfoWriteService updates) {
        this.logs = logs;
        this.calculator = calculator;
        this.search = search;
        this.updates = updates;
    }

    @Override
    public boolean revise(Long id, Long userId, BigDecimal height, BigDecimal weight)
            throws BaseException {
        if (search.countByHealthInfoIdAndSeqUserId(id, userId) == 0L) {
            return false;
        }
        HealthInfo entity = calculator.calculate(height, weight, logs.transactionId(), false);
        entity.setSeqHealthInfoId(id);
        updates.update(entity);
        return true;
    }
}
