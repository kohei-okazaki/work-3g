package jp.co.ha.business.recovery;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * 回復機能の利用制限と非同期送信の上限を環境ごとに設定する。
 *
 * @param windowMinutes
 *     発行制限に使う固定時間窓（分）
 * @param requestsPerSource
 *     送信元単位の申請上限
 * @param requestsPerAddress
 *     アドレス単位の申請上限
 * @param linksPerSource
 *     送信元単位のリンク照合の上限
 * @param mailLifetimeSeconds
 *     送信依頼が待機・再試行できる期限（秒）
 * @param retryDelaySeconds
 *     SESに明示的に拒否された後の待機時間（秒）
 * @param maxSendAttempts
 *     1件の依頼で許可する送信試行回数
 *
 * @version 1.0.0
 */
@ConfigurationProperties("dashboard.recovery")
@Validated
public record RecoverySettings(
        @DefaultValue("15") @Min(1) @Max(60) int windowMinutes,
        @DefaultValue("30") @Min(1) @Max(10000) int requestsPerSource,
        @DefaultValue("3") @Min(1) @Max(1000) int requestsPerAddress,
        @DefaultValue("60") @Min(1) @Max(10000) int linksPerSource,
        @DefaultValue("600") @Min(1) @Max(3600) int mailLifetimeSeconds,
        @DefaultValue("60") @Min(1) @Max(600) int retryDelaySeconds,
        @DefaultValue("3") @Min(1) @Max(10) int maxSendAttempts) {
}
