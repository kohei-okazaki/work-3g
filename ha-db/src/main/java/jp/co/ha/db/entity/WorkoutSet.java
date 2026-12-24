package jp.co.ha.db.entity;

import java.math.BigDecimal;

/**
 * 実施種目内の一セットを保存する。
 *
 * @param workoutId
 *     運動実績ID
 * @param exerciseNo
 *     種目の実施順
 * @param setNo
 *     セット番号
 * @param weightKg
 *     使用重量（kg）。自重では未指定
 * @param repetitions
 *     実施回数
 * @param restSeconds
 *     インターバル（秒）。省略可
 * @version 1.0.0
 */
public record WorkoutSet(Long workoutId, Integer exerciseNo, Integer setNo, BigDecimal weightKg,
        Integer repetitions, Integer restSeconds) {
}
