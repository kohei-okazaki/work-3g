package jp.co.ha.business.food.dto;

import java.time.LocalDate;

/**
 * 処理対象日と分析対象のマスタだけを保持する。
 *
 * @param targetDate
 *     分析の処理対象日
 * @param rows
 *     分類・成分・食品・食品別成分
 * @version 1.0.0
 */
public record FoodExport(LocalDate targetDate, FoodChunk rows) {
}
