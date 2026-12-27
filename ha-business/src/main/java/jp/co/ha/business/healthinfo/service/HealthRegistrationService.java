package jp.co.ha.business.healthinfo.service;

import java.math.BigDecimal;

import org.springframework.stereotype.Service;

import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.db.crud.HealthInfoWriteService;
import jp.co.ha.business.dto.BodyComposition;
import jp.co.ha.business.healthinfo.calculator.HealthMeasurementCalculator;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.entity.HealthInfo;

/**
 * 利用者の健康情報の登録。
 *
 * @version 1.0.0
 */
@Service
public class HealthRegistrationService {

    /** 通信ログの採番 */
    private final ApiLogComponent apiLogComponent;
    /** 基礎指標の計算 */
    private final HealthMeasurementCalculator calculator;
    /** 採番を伴う登録 */
    private final HealthInfoWriteService healthInfoWriteService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param apiLogComponent
     *     通信ログの採番
     * @param calculator
     *     基礎指標の計算
     * @param healthInfoWriteService
     *     採番を伴う登録
     */
    public HealthRegistrationService(ApiLogComponent apiLogComponent,
            HealthMeasurementCalculator calculator,
            HealthInfoWriteService healthInfoWriteService) {
        this.apiLogComponent = apiLogComponent;
        this.calculator = calculator;
        this.healthInfoWriteService = healthInfoWriteService;
    }

    /**
     * 未採番時のトランザクションIDを発行する。
     *
     * @return トランザクションID
     */
    public String transactionId() {
        return apiLogComponent.transactionId();
    }

    /**
     * 入力値と計算結果を登録する。
     *
     * @param seqUserId
     *     ユーザID
     * @param height
     *     身長
     * @param weight
     *     体重
     * @param transactionId
     *     トランザクションID
     * @param composition
     *     体組成
     * @return 採番済みの登録結果
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    public HealthInfo register(Long seqUserId, BigDecimal height, BigDecimal weight,
            String transactionId, BodyComposition composition) throws BaseException {
        HealthInfo entity = calculator.calculate(height, weight, transactionId, true);
        composition.applyTo(entity);
        entity.setSeqUserId(seqUserId);
        entity.setHealthInfoRegDate(DateTimeUtil.getSysDate());
        entity.setDeleteFlag(false);
        healthInfoWriteService.create(entity);
        return entity;
    }
}
