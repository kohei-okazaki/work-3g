package jp.co.ha.business.healthinfo.calculator;

import static jp.co.ha.common.exception.CommonErrorCode.DB_NO_DATA;

import java.math.BigDecimal;

import org.springframework.stereotype.Component;

import jp.co.ha.business.api.node.request.BasicHealthInfoCalcApiRequest;
import jp.co.ha.business.api.node.response.BasicHealthInfoCalcApiResponse.BasicHealthInfo;
import jp.co.ha.business.component.BasicHealthInfoCalcApiComponent;
import jp.co.ha.business.db.crud.BmiRangeMtSearchService;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.db.entity.BmiRangeMt;
import jp.co.ha.db.entity.HealthInfo;

/**
 * 登録と管理者編集で使用する基礎指標の計算と BMI 区分の決定。
 *
 * @version 1.0.0
 */
@Component
public class HealthMeasurementCalculator {

    /** BMI 区分マスタ */
    private final BmiRangeMtSearchService bmiRangeMtSearchService;
    /** 基礎指標の計算 API */
    private final BasicHealthInfoCalcApiComponent basicHealthInfoCalcApiComponent;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param bmiRangeMtSearchService
     *     BMI 区分マスタ
     * @param basicHealthInfoCalcApiComponent
     *     基礎指標の計算 API
     */
    public HealthMeasurementCalculator(BmiRangeMtSearchService bmiRangeMtSearchService,
            BasicHealthInfoCalcApiComponent basicHealthInfoCalcApiComponent) {
        this.bmiRangeMtSearchService = bmiRangeMtSearchService;
        this.basicHealthInfoCalcApiComponent = basicHealthInfoCalcApiComponent;
    }

    /**
     * 計算結果と対応する区分を取得する。登録は整数部、管理者編集は小数を含めて判定する。
     *
     * @param height
     *     身長
     * @param weight
     *     体重
     * @param transactionId
     *     トランザクションID
     * @param registration
     *     登録時は true
     * @return 指標と区分を設定した健康情報
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    public HealthInfo calculate(BigDecimal height, BigDecimal weight, String transactionId,
            boolean registration) throws BaseException {
        BasicHealthInfoCalcApiRequest input = new BasicHealthInfoCalcApiRequest();
        input.setHeight(height);
        input.setWeight(weight);
        BasicHealthInfo result = basicHealthInfoCalcApiComponent.callBasicHealthInfoCalcApi(input, transactionId)
                .getBasicHealthInfo();
        BigDecimal bmi = result.getBmi();
        BmiRangeMt range = bmiRangeMtSearchService.findAll().stream()
                .filter(e -> registration
                        ? e.getRangeMin().intValue() <= bmi.intValue()
                                && bmi.intValue() < e.getRangeMax().intValue()
                        : bmi.compareTo(BigDecimal.valueOf(e.getRangeMin())) >= 0
                                && bmi.compareTo(BigDecimal.valueOf(e.getRangeMax())) < 0)
                .findFirst()
                .orElseThrow(() -> new BusinessException(DB_NO_DATA, registration
                        ? "BMI範囲マスタが取得失敗しました。BMI範囲マスタを確認してください"
                        : "BMI範囲マスタの取得に失敗しました。データを確認してください。"));
        HealthInfo entity = new HealthInfo();
        if (registration) {
            entity.setHeight(height);
            entity.setWeight(weight);
            entity.setBmi(bmi);
            entity.setStandardWeight(result.getStandardWeight());
        } else {
            BeanUtil.copy(result, entity);
        }
        entity.setSeqBmiRangeMtId(range.getSeqBmiRangeMtId());
        return entity;
    }
}
