package jp.co.ha.db.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jp.co.ha.common.log.annotation.Ignore;

/**
 * 本人の履歴概要と、再照合のためにだけ使用する入力識別値を同じ行で取得する。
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
 * @param inputDigest
 *     保存時の入力識別値
 * @version 1.0.0
 */
public record AiHealthHistoryRow(long analysisId, String periodType, String executionType, LocalDate startDate,
        LocalDate endDate, LocalDateTime completedAt, boolean stub, @Ignore String summary, @Ignore String inputDigest) {

    /**
     * 照合後に入力識別値を含まない表示用の概要を作る。
     *
     * @return 本人の履歴概要
     */
    public AiHealthHistoryItem item() {
        return new AiHealthHistoryItem(analysisId, periodType, executionType, startDate, endDate, completedAt, stub,
                summary);
    }

    @Override
    public String toString() {
        return "AiHealthHistoryRow";
    }
}
