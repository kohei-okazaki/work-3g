package jp.co.ha.business.food.dto;

import java.time.LocalDate;

import jp.co.ha.db.dto.FoodVersionInfo;

/**
 * 処理対象日と出力時点の公開版、分析対象のマスタだけを保持する。
 *
 * @param targetDate
 *     分析の処理対象日
 * @param version
 *     公開実績のある版と出典
 * @param rows
 *     当該版の分類・成分・食品・食品別成分
 * @version 1.0.0
 */
public record FoodExport(LocalDate targetDate, FoodVersionInfo version,
        FoodChunk rows) {
}
