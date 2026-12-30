package jp.co.ha.db.dto;

import java.time.LocalDateTime;

/**
 * 重複判定・期限切れ回収に必要な現在の試行と状態を保持する。
 *
 * @param seqUserId
 *     所有者
 * @param analysisId
 *     分析ID
 * @param attemptNo
 *     実行世代兼試行番号
 * @param status
 *     実行状態
 * @param errorCode
 *     エラー区分
 * @param consentGeneration
 *     受付時の同意世代
 * @param scheduleGeneration
 *     定期受付時の設定世代
 * @param expiresAt
 *     実行期限または保持期限
 * @param invalidatedAt
 *     無効日時
 * @version 1.0.0
 */
public record AiHealthAnalysisState(long seqUserId, long analysisId, int attemptNo, String status,
        String errorCode, long consentGeneration, Long scheduleGeneration, LocalDateTime expiresAt,
        LocalDateTime invalidatedAt) {

    @Override
    public String toString() {
        return "AiHealthAnalysisState";
    }
}
