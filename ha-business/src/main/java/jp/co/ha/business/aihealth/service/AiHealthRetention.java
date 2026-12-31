package jp.co.ha.business.aihealth.service;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * 日本時間で算出する本文と会計記録の保持期間。
 *
 * @param successDays
 *     成功本文の完了後の日数
 * @param failureDays
 *     失敗・見送りの完了後の日数
 * @param ledgerDays
 *     明細・日次枠・定期進捗の対象月末からの日数
 * @param monthlyMonths
 *     匿名集計の対象月末からの月数
 * @version 1.0.0
 */
@ConfigurationProperties("ai-health.retention")
public record AiHealthRetention(@DefaultValue("90") int successDays, @DefaultValue("30") int failureDays,
        @DefaultValue("90") int ledgerDays, @DefaultValue("13") int monthlyMonths) {

    /**
     * 設定の誤りで保持中の記録を削除しない。
     *
     * @throws IllegalArgumentException
     *     保持期間が正でない場合
     */
    public AiHealthRetention {
        if (successDays < 1 || failureDays < 1 || ledgerDays < 1 || monthlyMonths < 1) {
            throw new IllegalArgumentException("AI健康分析の保持期間は正の値が必要です");
        }
    }
}
