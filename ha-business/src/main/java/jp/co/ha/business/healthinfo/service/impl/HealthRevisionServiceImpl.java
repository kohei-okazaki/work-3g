package jp.co.ha.business.healthinfo.service.impl;

import java.math.BigDecimal;
import java.util.function.UnaryOperator;

import org.springframework.stereotype.Service;

import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.db.crud.HealthInfoSearchService;
import jp.co.ha.business.db.crud.HealthInfoWriteService;
import jp.co.ha.business.dto.BodyComposition;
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
    private final ApiLogComponent apiLogComponent;
    /** 基礎指標の計算 */
    private final HealthMeasurementCalculator calculator;
    /** 所有者の確認 */
    private final HealthInfoSearchService healthInfoSearchService;
    /** 計算済みの健康情報の更新 */
    private final HealthInfoWriteService healthInfoWriteService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param apiLogComponent
     *     通信ログの採番
     * @param calculator
     *     基礎指標の計算
     * @param healthInfoSearchService
     *     所有者の確認
     * @param healthInfoWriteService
     *     計算済みの健康情報の更新
     */
    public HealthRevisionServiceImpl(ApiLogComponent apiLogComponent,
            HealthMeasurementCalculator calculator,
            HealthInfoSearchService healthInfoSearchService,
            HealthInfoWriteService healthInfoWriteService) {
        this.apiLogComponent = apiLogComponent;
        this.calculator = calculator;
        this.healthInfoSearchService = healthInfoSearchService;
        this.healthInfoWriteService = healthInfoWriteService;
    }

    @Override
    public boolean revise(Long seqHealthInfoId, Long seqUserId, BigDecimal height, BigDecimal weight,
            UnaryOperator<BodyComposition> revision) throws BaseException {
        var rows = healthInfoSearchService.findByHealthInfoIdAndSeqUserId(seqHealthInfoId, seqUserId);
        if (rows.size() != 1) {
            return false;
        }
        var current = rows.getFirst();
        var composition = revision.apply(new BodyComposition(current.getBodyFatPercentage(),
                current.getMuscleMass(), current.getWaistCircumference()));
        if (!composition.validFor(weight)) {
            return false;
        }
        HealthInfo entity = calculator.calculate(height, weight, apiLogComponent.transactionId(), false);
        composition.applyTo(entity);
        entity.setSeqUserId(seqUserId);
        entity.setSeqHealthInfoId(seqHealthInfoId);
        healthInfoWriteService.update(entity);
        return true;
    }
}
