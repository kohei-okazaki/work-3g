package jp.co.ha.db.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 推定値と欠損を区別した未丸めの小計を保持する。
 *
 * @param mealDate
 *     食事日
 * @param nutrientCode
 *     保存時の成分コード
 * @param nutrientName
 *     成分名
 * @param unit
 *     保存時の単位
 * @param displayScale
 *     表示小数桁
 * @param valueStatus
 *     保存時の数値状態
 * @param itemCount
 *     この状態の明細数
 * @param amount
 *     未丸めの小計。数値がない状態はnull
 * @version 1.0.0
 */
public record DailyNutrientSum(LocalDate mealDate, String nutrientCode, String nutrientName,
        String unit, int displayScale, String valueStatus, int itemCount,
        BigDecimal amount) {
}
