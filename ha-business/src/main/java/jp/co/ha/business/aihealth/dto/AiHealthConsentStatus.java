package jp.co.ha.business.aihealth.dto;

import java.time.LocalDateTime;

/**
 * 本人の最新設定と現行の同意文面を照合した利用可否。初回は両世代をゼロとする。
 *
 * @param active
 *     現行版に同意し停止していない場合はtrue
 * @param scheduled
 *     定期実行も有効な場合はtrue
 * @param consentedAt
 *     最後の同意日時。未同意ならnull
 * @param stoppedAt
 *     停止日時。停止中以外はnull
 * @param consentVersion
 *     同意した版。未同意ならnull
 * @param currentVersion
 *     現在表示する文面の版
 * @param consentGeneration
 *     同意と停止の世代
 * @param scheduleGeneration
 *     定期設定の世代
 * @version 1.0.0
 */
public record AiHealthConsentStatus(boolean active, boolean scheduled, LocalDateTime consentedAt,
        LocalDateTime stoppedAt, String consentVersion, String currentVersion, long consentGeneration,
        long scheduleGeneration) {

    /**
     * 受付時の世代と比較し、再同意後も過去の実行を復活させない。
     *
     * @param consent
     *     受付時の同意世代
     * @param schedule
     *     受付時の定期世代。手動ならnull
     * @return 今も同じ条件で利用可能な場合はtrue
     */
    public boolean permits(long consent, Long schedule) {
        return active && consentGeneration == consent
                && (schedule == null || scheduled && scheduleGeneration == schedule);
    }

    @Override
    public String toString() {
        return "AiHealthConsentStatus";
    }
}
