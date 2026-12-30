package jp.co.ha.db.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * AI健康分析定期実行の状態を保持する。
 *
 * @param periodType
 *     分析区分
 * @param baseDate
 *     基準日
 * @param runId
 *     所有実行ID
 * @param generation
 *     取得世代
 * @param leaseUntil
 *     所有期限
 * @param processedCount
 *     処理済み件数
 * @param status
 *     実行状態
 * @version 1.0.0
 */
public record AiHealthAnalysisJob(String periodType, LocalDate baseDate, String runId, long generation,
        LocalDateTime leaseUntil, int processedCount, String status) {

    @Override
    public String toString() {
        return "AiHealthAnalysisJob";
    }
}
