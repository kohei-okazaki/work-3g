package jp.co.ha.business.healthinfo.service.impl;

import java.math.BigDecimal;

import org.springframework.stereotype.Service;

import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.db.crud.HealthInfoWriteService;
import jp.co.ha.business.healthinfo.calculator.HealthMeasurementCalculator;
import jp.co.ha.business.healthinfo.service.HealthRegistrationService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.entity.HealthInfo;

/**
 * 利用者の健康情報の登録の実装。
 *
 * @version 1.0.0
 */
@Service
public class HealthRegistrationServiceImpl implements HealthRegistrationService {

    /** 通信ログの採番 */
    private final ApiLogComponent logs;
    /** 基礎指標の計算 */
    private final HealthMeasurementCalculator calculator;
    /** 採番を伴う登録 */
    private final HealthInfoWriteService records;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param logs
     *     通信ログの採番
     * @param calculator
     *     基礎指標の計算
     * @param records
     *     採番を伴う登録
     */
    public HealthRegistrationServiceImpl(ApiLogComponent logs,
            HealthMeasurementCalculator calculator,
            HealthInfoWriteService records) {
        this.logs = logs;
        this.calculator = calculator;
        this.records = records;
    }

    @Override
    public String transactionId() {
        return logs.transactionId();
    }

    @Override
    public HealthInfo register(Long userId, BigDecimal height, BigDecimal weight,
            String transactionId) throws BaseException {
        HealthInfo entity = calculator.calculate(height, weight, transactionId, true);
        entity.setSeqUserId(userId);
        entity.setHealthInfoRegDate(DateTimeUtil.getSysDate());
        entity.setDeleteFlag(false);
        records.create(entity);
        return entity;
    }
}
