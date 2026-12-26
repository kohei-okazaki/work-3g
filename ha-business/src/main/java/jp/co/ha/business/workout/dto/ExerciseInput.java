package jp.co.ha.business.workout.dto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 種目別の実施内容。
 *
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
 * @param sets
 *     実施順のセット一覧。筋トレ以外は空
 * @version 1.0.0
 */
public record ExerciseInput(Long exerciseId, Integer minutes, BigDecimal distanceKm,
        Integer steps, BigDecimal calories, String calorieSource, List<SetInput> sets) {

    /**
     * 未入力の行を検証できる状態のまま、セット順と内容を固定する。
     *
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
     * @param sets
     *     実施順のセット一覧。筋トレ以外は空
     */
    public ExerciseInput {
        sets = sets == null ? null : Collections.unmodifiableList(new ArrayList<>(sets));
    }
}
