package jp.co.ha.db.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 本人の有効な分析結果と、その試行に対応する利用量を保持する。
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
 * @param resultJson
 *     検証済み分析結果
 * @param modelId
 *     モデルID
 * @param promptVersion
 *     プロンプト版
 * @param inputTokens
 *     入力トークン数
 * @param outputTokens
 *     出力トークン数
 * @param totalTokens
 *     合計トークン数
 * @param settledUsd
 *     精算額（USD）
 * @version 1.0.0
 */
public record AiHealthAnalysisResult(long analysisId, String periodType, String executionType,
        LocalDate startDate, LocalDate endDate, LocalDateTime completedAt, boolean stub, String resultJson,
        String modelId, String promptVersion, Integer inputTokens, Integer outputTokens, Integer totalTokens,
        BigDecimal settledUsd) {

    @Override
    public String toString() {
        return "AiHealthAnalysisResult";
    }
}
