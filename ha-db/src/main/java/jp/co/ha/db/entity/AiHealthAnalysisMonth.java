package jp.co.ha.db.entity;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * AI健康分析月次利用枠の状態を保持する。
 *
 * @param usageMonth
 *     利用月初日
 * @param budgetUsd
 *     月間上限額（USD）
 * @param reservedUsd
 *     予約残額（USD）
 * @param spentUsd
 *     精算済額（USD）
 * @param priceVersion
 *     適用料金版
 * @param reconciled
 *     照合済み
 * @version 1.0.0
 */
public record AiHealthAnalysisMonth(LocalDate usageMonth, BigDecimal budgetUsd, BigDecimal reservedUsd,
        BigDecimal spentUsd, String priceVersion, boolean reconciled) {

    @Override
    public String toString() {
        return "AiHealthAnalysisMonth";
    }
}
