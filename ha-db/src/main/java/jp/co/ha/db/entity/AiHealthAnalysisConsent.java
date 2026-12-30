package jp.co.ha.db.entity;

import java.time.LocalDateTime;

/**
 * AI健康分析利用同意の状態を保持する。
 *
 * @param seqUserId
 *     所有者
 * @param consented
 *     同意状態
 * @param consentedAt
 *     同意日時
 * @param stoppedAt
 *     利用停止日時
 * @param consentVersion
 *     同意文面版
 * @param consentGeneration
 *     同意世代
 * @param scheduled
 *     定期分析有効
 * @param scheduleGeneration
 *     定期設定世代
 * @version 1.0.0
 */
public record AiHealthAnalysisConsent(long seqUserId, boolean consented, LocalDateTime consentedAt,
        LocalDateTime stoppedAt, String consentVersion, long consentGeneration, boolean scheduled,
        long scheduleGeneration) {

    @Override
    public String toString() {
        return "AiHealthAnalysisConsent";
    }
}
