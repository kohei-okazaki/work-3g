package jp.co.ha.db.entity;

import java.time.LocalDate;

/**
 * AI健康分析本人日次利用枠の状態を保持する。
 *
 * @param seqUserId
 *     所有者
 * @param usageDate
 *     利用日
 * @param reservedCount
 *     手動予約回数
 * @param usedCount
 *     手動消費回数
 * @version 1.0.0
 */
public record AiHealthAnalysisUserDay(long seqUserId, LocalDate usageDate, int reservedCount, int usedCount) {

    @Override
    public String toString() {
        return "AiHealthAnalysisUserDay";
    }
}
