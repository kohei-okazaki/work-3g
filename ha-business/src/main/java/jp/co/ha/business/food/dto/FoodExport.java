package jp.co.ha.business.food.dto;

import java.time.LocalDate;

import jp.co.ha.db.dto.FoodVersionInfo;

/**
 * 同じ取込から確定した配置日、原本と版、分析対象のマスタだけを保持する。
 *
 * @param targetDate
 *     原本の配置日
 * @param sourceSha256
 *     原本のチェックサム
 * @param version
 *     公開実績のある版と出典
 * @param rows
 *     当該版の分類・成分・食品・食品別成分
 * @version 1.0.0
 */
public record FoodExport(LocalDate targetDate, String sourceSha256, FoodVersionInfo version,
        FoodChunk rows) {
}
