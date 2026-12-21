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
 * @version 1.0.0
 */
public record DailyMeasurement(LocalDate date, BigDecimal weight, BigDecimal bmi) {
}
