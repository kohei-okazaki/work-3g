package jp.co.ha.db.entity;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 適用開始日から有効な本人の摂取目標を保持する。全項目の未設定も履歴に残す。
 *
 * @param seqUserId
 *     一般利用者ID
 * @param effectiveFrom
 *     日本時間の適用開始日
 * @param energyKcal
 *     目標エネルギー（kcal）。未設定はnull
 * @param proteinG
 *     目標たんぱく質量（g）。未設定はnull
 * @param fatG
 *     目標脂質量（g）。未設定はnull
 * @param carbohydrateG
 *     目標炭水化物量（g）。未設定はnull
 * @version 1.0.0
 */
public record NutritionGoal(long seqUserId, LocalDate effectiveFrom, BigDecimal energyKcal,
        BigDecimal proteinG, BigDecimal fatG, BigDecimal carbohydrateG) {
}
