package jp.co.ha.db.dto;

import java.time.LocalDate;

/**
 * 記録日の明細数と出典の参照先を保持する。
 *
 * @param mealDate
 *     食事日
 * @param itemCount
 *     食事明細数
 * @version 1.0.0
 */
public record DailyMealCount(LocalDate mealDate, int itemCount) {
}
