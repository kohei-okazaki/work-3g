package jp.co.ha.db.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * AI健康分析利用明細の状態を保持する。
 *
 * @param analysisId
 *     分析ID
 * @param attemptNo
 *     試行番号
 * @param usageDate
 *     利用日
 * @param executionType
 *     実行区分
 * @param jobPeriod
 *     定期分析区分
 * @param baseDate
 *     定期基準日
 * @param modelId
 *     モデルID
 * @param priceVersion
 *     受付時の料金版
 * @param currency
 *     通貨
 * @param inputRate
 *     入力百万トークン単価
 * @param outputRate
 *     出力百万トークン単価
 * @param maxUsd
 *     最大予約額（USD）
 * @param settledUsd
 *     精算額（USD）
 * @param inputTokens
 *     入力トークン数
 * @param outputTokens
 *     出力トークン数
 * @param totalTokens
 *     合計トークン数
 * @param usageStatus
 *     利用状態
 * @param outcome
 *     実行結果区分
 * @param reservedAt
 *     予約日時
 * @param reservedUntil
 *     送信許可期限
 * @param sentAt
 *     送信許可日時
 * @param requestId
 *     照合用要求ID
 * @version 1.0.0
 */
public record AiHealthAnalysisUsage(long analysisId, int attemptNo, LocalDate usageDate, String executionType,
        String jobPeriod, LocalDate baseDate, String modelId, String priceVersion, String currency,
        BigDecimal inputRate, BigDecimal outputRate, BigDecimal maxUsd, BigDecimal settledUsd,
        Integer inputTokens, Integer outputTokens, Integer totalTokens, String usageStatus, String outcome,
        LocalDateTime reservedAt, LocalDateTime reservedUntil, LocalDateTime sentAt, String requestId) {

    @Override
    public String toString() {
        return "AiHealthAnalysisUsage";
    }
}
