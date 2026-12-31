package jp.co.ha.common.system;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 手動・定期で共有する利用枠。出力上限は通信側の設定を使う。
 *
 * @param manualDailyLimit
 *     一般利用者ごとの手動回数
 * @param dailyLimit
 *     手動と定期を合わせた全体回数
 * @param batchLimit
 *     定期の1起動の件数
 * @param maxInputTokens
 *     指示を含む入力上限
 * @param monthlyBudgetUsd
 *     月間予算
 * @param prices
 *     モデル・推論経路別の料金履歴
 * @version 1.0.0
 */
@ConfigurationProperties("ai-health.usage")
public record AiHealthUsageProperties(int manualDailyLimit, int dailyLimit, int batchLimit,
        int maxInputTokens, BigDecimal monthlyBudgetUsd, List<Price> prices) {

    /** 取得後に料金履歴を変更できないようにする。 */
    public AiHealthUsageProperties {
        prices = prices == null ? List.of() : List.copyOf(prices);
    }

    /**
     * 追加機能を含む1試行の料金条件。
     *
     * @param modelId
     *     直接指定のモデルIDまたは国内推論プロファイルID
     * @param region
     *     送信元リージョン
     * @param version
     *     月次枠と照合する料金版
     * @param validFrom
     *     適用開始日時（日本時間、境界を含む）
     * @param validUntil
     *     適用終了日時（境界を除く）。未定ならnull
     * @param currency
     *     通貨
     * @param inputRate
     *     入力百万トークン単価
     * @param outputRate
     *     出力百万トークン単価
     * @param maxAdditionalUsd
     *     追加額の上限。追加機能なしは明示的にゼロ
     * @version 1.0.0
     */
    public record Price(String modelId, String region, String version, LocalDateTime validFrom,
            LocalDateTime validUntil, String currency, BigDecimal inputRate, BigDecimal outputRate,
            BigDecimal maxAdditionalUsd) {
    }
}
