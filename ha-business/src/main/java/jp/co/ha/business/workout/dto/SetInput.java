package jp.co.ha.business.workout.dto;

import java.math.BigDecimal;

/**
 * セット単位の実績。配列順を番号とする。
 *
 * @param weightKg
 *     使用重量（kg）。自重では未指定
 * @param repetitions
 *     実施回数
 * @param restSeconds
 *     インターバル（秒）。省略可
 * @version 1.0.0
 */
public record SetInput(BigDecimal weightKg, Integer repetitions, Integer restSeconds) {
}
