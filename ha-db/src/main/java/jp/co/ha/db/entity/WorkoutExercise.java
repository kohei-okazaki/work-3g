package jp.co.ha.db.entity;

import java.math.BigDecimal;

/**
 * 実績内の一種目を保存する。
 *
 * @param workoutId
 *     運動実績ID
 * @param exerciseNo
 *     種目の実施順
 * @param exerciseId
 *     運動種目ID
 * @param minutes
 *     種目の所要時間（分）
 * @param distanceKm
 *     移動距離（km）。省略可
 * @param steps
 *     歩数。省略可
 * @param calories
 *     消費カロリー（kcal）。省略可
 * @param calorieSource
 *     消費量の実測・推定区分。消費量なしなら未指定
 * @version 1.0.0
 */
public record WorkoutExercise(Long workoutId, Integer exerciseNo, Long exerciseId,
        Integer minutes, BigDecimal distanceKm, Integer steps, BigDecimal calories,
        String calorieSource) {
}
