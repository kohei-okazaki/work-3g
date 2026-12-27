package jp.co.ha.db.dto;

import java.time.LocalDate;

/**
 * 記録日の明細数と出典の参照先を保持する。
 *
 * @param mealDate
 *     食事日
 * @param versionId
 *     登録時の食品成分表の版ID
 * @param itemCount
 *     食事明細数
 * @version 1.0.0
 */
public record DailyMealCount(LocalDate mealDate, long versionId, int itemCount) {
}
