package jp.co.ha.business.healthinfo.service;

import static jp.co.ha.business.healthinfo.type.HealthInfoStatus.DOWN;
import static jp.co.ha.business.healthinfo.type.HealthInfoStatus.EVEN;
import static jp.co.ha.business.healthinfo.type.HealthInfoStatus.INCREASE;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.stereotype.Service;

import jp.co.ha.business.healthinfo.type.HealthInfoStatus;

/**
 * 健康情報計算サービス
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoCalcService {

    /**
     * 健康情報ステータスを返す
     *
     * @param inputWeight
     *     入力値
     * @param beforeWeight
     *     以前の体重
     * @return 健康情報ステータス
     */
    public HealthInfoStatus getHealthInfoStatus(BigDecimal inputWeight,
            BigDecimal beforeWeight) {

        HealthInfoStatus status;
        if (beforeWeight.compareTo(inputWeight) == 0) {
            status = EVEN;
        } else if (beforeWeight.compareTo(inputWeight) == -1) {
            status = INCREASE;
        } else {
            status = DOWN;
        }
        return status;
    }

    /**
     * 最後に入力した体重と今の体重の差を計算
     *
     * @param before
     *     前の体重
     * @param now
     *     今の体重
     * @return 体重の差(小数第2位を四捨五入する)
     */
    public BigDecimal calcDiffWeight(BigDecimal before, BigDecimal now) {
        return now.subtract(before).abs().setScale(1, RoundingMode.HALF_UP);
    }

}
