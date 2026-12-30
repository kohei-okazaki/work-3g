package jp.co.ha.db.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 日別の最終測定と、集計元の変更を検知するための情報。
 *
 * @param seqHealthInfoId
 *     同時刻の順位を決める健康情報ID
 * @param measuredAt
 *     測定日時
 * @param updatedAt
 *     更新日時
 * @param weight
 *     体重（kg）
 * @param bmi
 *     BMI（kg/m²）
 * @param bodyFatPercentage
 *     体脂肪率（%）。未測定はnull
 * @param muscleMass
 *     筋肉量（kg）。未測定はnull
 * @param waistCircumference
 *     腹囲（cm）。未測定はnull
 * @version 1.0.0
 */
public record AiHealthMeasurement(long seqHealthInfoId, LocalDateTime measuredAt, LocalDateTime updatedAt,
        BigDecimal weight, BigDecimal bmi, BigDecimal bodyFatPercentage, BigDecimal muscleMass,
        BigDecimal waistCircumference) {

    @Override
    public String toString() {
        return "AiHealthMeasurement";
    }
}
