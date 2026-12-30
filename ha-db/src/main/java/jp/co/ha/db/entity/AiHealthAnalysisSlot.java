package jp.co.ha.db.entity;

import java.time.LocalDateTime;

/**
 * AI健康分析同時実行枠の状態を保持する。
 *
 * @param slotNo
 *     枠番号
 * @param analysisId
 *     使用中の分析ID
 * @param attemptNo
 *     使用中の試行番号
 * @param generation
 *     取得世代
 * @param leaseUntil
 *     占有期限
 * @version 1.0.0
 */
public record AiHealthAnalysisSlot(int slotNo, Long analysisId, Integer attemptNo, long generation,
        LocalDateTime leaseUntil) {

    @Override
    public String toString() {
        return "AiHealthAnalysisSlot";
    }
}
