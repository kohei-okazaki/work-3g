package jp.co.ha.db.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 履歴一覧の一行に必要な本人の分析概要を保持する。
 *
 * @param analysisId
 *     分析ID
 * @param periodType
 *     分析区分
 * @param executionType
 *     実行区分
 * @param startDate
 *     対象開始日
 * @param endDate
 *     対象終了日
 * @param completedAt
 *     実行完了日時
 * @param stub
 *     スタブ識別
 * @param summary
 *     検証済みの総評
 * @version 1.0.0
 */
public record AiHealthHistoryItem(long analysisId, String periodType, String executionType, LocalDate startDate,
        LocalDate endDate, LocalDateTime completedAt, boolean stub, String summary) {

    @Override
    public String toString() {
        return "AiHealthHistoryItem";
    }
}
