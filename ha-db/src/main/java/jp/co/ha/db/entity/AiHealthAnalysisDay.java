package jp.co.ha.db.entity;

import java.time.LocalDate;

/**
 * AI健康分析日次利用枠の状態を保持する。
 *
 * @param usageDate
 *     利用日
 * @param usageMonth
 *     利用月初日
 * @param reservedCount
 *     全体予約回数
 * @param usedCount
 *     全体消費回数
 * @version 1.0.0
 */
public record AiHealthAnalysisDay(LocalDate usageDate, LocalDate usageMonth, int reservedCount, int usedCount) {

    @Override
    public String toString() {
        return "AiHealthAnalysisDay";
    }
}
