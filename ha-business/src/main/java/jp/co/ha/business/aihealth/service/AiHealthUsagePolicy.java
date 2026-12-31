package jp.co.ha.business.aihealth.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.boot.context.properties.bind.BindException;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import jp.co.ha.common.aws.BedrockProperties;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.system.AiHealthUsageProperties;
import jp.co.ha.common.system.AiHealthUsageProperties.Price;
import jp.co.ha.db.dto.AiHealthExecution;

/**
 * 通信設定と利用制限を照合し、実行時点の料金を一意に特定する。推論クライアントは取得しない。
 *
 * @version 1.0.0
 */
@Component
public class AiHealthUsagePolicy {

    /** 設定内容や例外本文を含めず停止理由だけを残す */
    private static final Logger logger = LoggerFactory.getLogger(AiHealthUsagePolicy.class);
    /** 実行環境ごとの通信モードと外部設定 */
    private final Environment environment;
    /** 実通信が許可された環境だけに登録される検証済み設定 */
    private final Optional<BedrockProperties> connection;

    /**
     * 無効・スタブ環境には実通信用Beanを要求しない。
     *
     * @param environment
     *     実行環境
     * @param connection
     *     実通信設定
     */
    AiHealthUsagePolicy(Environment environment, Optional<BedrockProperties> connection) {
        this.environment = environment;
        this.connection = connection;
    }

    /**
     * 新規生成時だけ外部設定を変換する。価格改定の境界は日本時間で評価する。
     *
     * @param execution
     *     ロック済みの処理中の試行
     * @param now
     *     現在日時
     * @return 適用条件。停止中・設定不備・実行期限切れはnull
     */
    public Quote quote(AiHealthExecution execution, LocalDateTime now) {
        if (execution == null || !execution.expiresAt().isAfter(now)
                || !"true".equalsIgnoreCase(environment.getProperty("aws.bedrock.enabled"))
                || !Boolean.toString(execution.stub()).equalsIgnoreCase(environment.getProperty("aws.bedrock.stubflag"))) {
            return null;
        }
        try {
            var binder = Binder.get(environment);
            var limits = binder.bind("ai-health.usage", AiHealthUsageProperties.class).orElse(null);
            Integer output = binder.bind("aws.bedrock.max-tokens", Integer.class).orElse(null);
            if (limits == null || limits.maxInputTokens() <= 0 || output == null || output <= 0
                    || limits.batchLimit() <= 0) {
                return null;
            }
            if (execution.stub()) {
                return new Quote(limits, output, null, BigDecimal.ZERO, 0);
            }
            var settings = connection.orElse(null);
            if (settings == null || !settings.isValid() || settings.maxTokens() != output
                    || !settings.modelId().equals(execution.modelId())
                    || !execution.routeId().equals(environment.getProperty("aws.region"))
                    || limits.manualDailyLimit() <= 0 || limits.dailyLimit() <= 0
                    || !positive(limits.monthlyBudgetUsd())) {
                return null;
            }
            var price = applicable(limits, execution, now);
            if (price == null) {
                return null;
            }
            var maximum = cost(price.inputRate(), price.outputRate(), limits.maxInputTokens(),
                    output, price.maxAdditionalUsd());
            return positive(maximum) ? new Quote(limits, output, price, maximum, settings.apiCallTimeout()) : null;
        } catch (BindException e) {
            logger.warn("AI健康分析の制限値または料金を変換できないため新規生成を停止します。");
            return null;
        }
    }

    /**
     * 単価を百万トークン当たりとして追加額を加え、合計を一度だけ台帳の精度に切り上げる。
     *
     * @param inputRate
     *     入力単価
     * @param outputRate
     *     出力単価
     * @param input
     *     入力トークン数
     * @param output
     *     出力トークン数
     * @param additional
     *     追加機能の上限額または実績額
     * @return 概算額（USD）
     */
    public static BigDecimal cost(BigDecimal inputRate, BigDecimal outputRate, int input,
            int output, BigDecimal additional) {
        return inputRate.multiply(BigDecimal.valueOf(input)).add(outputRate.multiply(BigDecimal.valueOf(output)))
                .movePointLeft(6).add(additional).setScale(12, RoundingMode.CEILING);
    }

    /**
     * 誤った通貨や曖昧な料金期間では送信を許可しない。
     *
     * @param limits
     *     利用設定
     * @param execution
     *     実行条件
     * @param now
     *     適用時点
     * @return 単一の有効料金。未確定ならnull
     */
    private Price applicable(AiHealthUsageProperties limits, AiHealthExecution execution, LocalDateTime now) {
        Price selected = null;
        for (var price : limits.prices()) {
            if (!execution.modelId().equals(price.modelId()) || !execution.routeId().equals(price.region())) {
                continue;
            }
            if (price.validFrom() == null || price.validUntil() != null
                    && !price.validUntil().isAfter(price.validFrom())) {
                return null;
            }
            if (now.isBefore(price.validFrom()) || price.validUntil() != null && !now.isBefore(price.validUntil())) {
                continue;
            }
            if (selected != null || !"USD".equals(price.currency()) || price.version() == null
                    || price.version().isBlank() || price.version().length() > 64
                    || !positive(price.inputRate()) || !positive(price.outputRate())
                    || !representable(price.maxAdditionalUsd())) {
                return null;
            }
            selected = price;
        }
        return selected;
    }

    /**
     * 無料と設定漏れを混同しないよう予算と単価には正数を求める。
     *
     * @param amount
     *     設定額
     * @return 保存可能な正数ならtrue
     */
    private boolean positive(BigDecimal amount) {
        return representable(amount) && amount.signum() > 0;
    }

    /**
     * DECIMAL(24,12)への保存時の桁あふれと単価の丸めを防ぐ。
     *
     * @param amount
     *     設定額
     * @return 非負かつ指定精度内ならtrue
     */
    private boolean representable(BigDecimal amount) {
        return amount != null && amount.signum() >= 0 && amount.scale() <= 12
                && (long) amount.precision() - amount.scale() <= 12;
    }

    /**
     * 現在の条件に対する最大見積。スタブは実通信料金も通信時間もゼロとする。
     *
     * @param limits
     *     設定上限
     * @param maxOutputTokens
     *     通信側の出力上限
     * @param price
     *     適用単価。スタブはnull
     * @param maximum
     *     追加機能を含む最大想定額
     * @param timeoutMillis
     *     通信全体のタイムアウト
     * @version 1.0.0
     */
    public record Quote(AiHealthUsageProperties limits, int maxOutputTokens, Price price,
            BigDecimal maximum, int timeoutMillis) {
    }
}
