package jp.co.ha.db.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 各日の最終測定値を保持する。
 *
 * @param date
 *     測定日
 * @param weight
 *     体重
 * @param bmi
 *     BMI
 * @param bodyFatPercentage
 *     体脂肪率。未測定時はnull
 * @param muscleMass
 *     筋肉量。未測定時はnull
 * @version 1.0.0
 */
public record DailyMeasurement(LocalDate date, BigDecimal weight, BigDecimal bmi,
        BigDecimal bodyFatPercentage, BigDecimal muscleMass) {

    /**
     * 体組成を記録していない日を表す。
     *
     * @param date
     *     測定日
     * @param weight
     *     体重
     * @param bmi
     *     BMI
     */
    public DailyMeasurement(LocalDate date, BigDecimal weight, BigDecimal bmi) {
        this(date, weight, bmi, null, null);
    }
}
