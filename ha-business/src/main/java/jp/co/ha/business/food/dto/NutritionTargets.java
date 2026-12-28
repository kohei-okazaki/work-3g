package jp.co.ha.business.food.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 指定日に適用する目標。初回の設定前と明示的な全解除を開始日で区別する。
 *
 * @param effectiveFrom
 *     適用開始日。初回の設定前はnull
 * @param goals
 *     1日分の設定
 * @version 1.0.0
 */
public record NutritionTargets(LocalDate effectiveFrom, Goals goals) {

    /**
     * 1日当たりの入力値。項目ごとに未設定を許可する。
     *
     * @param energyKcal
     *     エネルギー（kcal）
     * @param proteinG
     *     たんぱく質（g）
     * @param fatG
     *     脂質（g）
     * @param carbohydrateG
     *     炭水化物（g）
     * @version 1.0.0
     */
    public record Goals(BigDecimal energyKcal, BigDecimal proteinG, BigDecimal fatG, BigDecimal carbohydrateG) {
    }
}
