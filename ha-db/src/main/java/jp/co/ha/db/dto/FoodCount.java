package jp.co.ha.db.dto;

/**
 * 公開前の分布照合に使用する集計結果。
 *
 * @param code
 *     群コードまたは数値状態
 * @param total
 *     登録件数
 * @version 1.0.0
 */
public record FoodCount(
        String code, long total) {
}
