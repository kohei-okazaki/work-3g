package jp.co.ha.db.dto;

import java.math.BigDecimal;

/**
 * 指定期間の利用者別または全体の実通信状況を保持する。
 *
 * @param count
 *     試行数
 * @param inputTokens
 *     入力トークン合計。判明分なしはnull
 * @param outputTokens
 *     出力トークン合計。判明分なしはnull
 * @param reservedUsd
 *     予約残額（USD）
 * @param spentUsd
 *     精算済額（USD）
 * @version 1.0.0
 */
public record AiHealthUsageSummary(long count, Long inputTokens, Long outputTokens,
        BigDecimal reservedUsd, BigDecimal spentUsd) {

    @Override
    public String toString() {
        return "AiHealthUsageSummary";
    }
}
