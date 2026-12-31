package jp.co.ha.business.aihealth.service;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mock.env.MockEnvironment;

import jp.co.ha.common.aws.BedrockProperties;
import jp.co.ha.db.dto.AiHealthExecution;

/**
 * 共通YAMLの試算と料金改定、トークン精度、無効な設定での生成拒否を確認する。
 *
 * @version 1.0.0
 */
public class AiHealthUsagePolicyTest {

    /** 東京発の直接呼び出し */
    private static final String MODEL = "amazon.nova-lite-v1:0";
    /** 料金の改定境界 */
    private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 1, 0, 0);
    /** 外部設定の先頭の料金 */
    private static final String PRICE = "ai-health.usage.prices[0].";
    /** 通信を伴わない設定の差し替え */
    private final MockEnvironment environment = new MockEnvironment()
            .withProperty("aws.bedrock.enabled", "true").withProperty("aws.bedrock.stubflag", "false")
            .withProperty("aws.bedrock.max-tokens", "1000").withProperty("aws.region", "ap-northeast-1")
            .withProperty("ai-health.usage.manual-daily-limit", "5").withProperty("ai-health.usage.daily-limit", "100")
            .withProperty("ai-health.usage.max-input-tokens", "3000").withProperty("ai-health.usage.batch-limit", "100")
            .withProperty("ai-health.usage.monthly-budget-usd", "5");

    /** 両モデルの上限例と標準例を百万トークン単価で再現する。 */
    @Test
    void matchesPublishedEstimates() {
        new ApplicationContextRunner().withInitializer(new ConfigDataApplicationContextInitializer())
                .withPropertyValues("spring.config.location=classpath:/common.yml",
                        "aws.bedrock.enabled=true", "aws.bedrock.stubflag=false")
                .run(context -> {
                    for (String model : new String[] { MODEL, "jp.amazon.nova-2-lite-v1:0" }) {
                        var policy = new AiHealthUsagePolicy(context.getEnvironment(), connection(model));
                        var quote = policy.quote(execution(model, false), NOW);
                        assertNotNull(quote);
                        assertEquals(1000, quote.maxOutputTokens());
                        var limits = quote.limits();
                        assertEquals(5, limits.manualDailyLimit());
                        assertEquals(100, limits.dailyLimit());
                        assertEquals(100, limits.batchLimit());
                        assertEquals(3000, limits.maxInputTokens());
                        assertEquals(new BigDecimal("5"), limits.monthlyBudgetUsd());
                        assertEquals("tokyo-20261229", quote.price().version());
                        assertEquals(new BigDecimal(MODEL.equals(model) ? "0.000504000000" : "0.004499000000"),
                                quote.maximum());
                        assertEquals(new BigDecimal(MODEL.equals(model) ? "0.000252000000" : "0.002249500000"),
                                AiHealthUsagePolicy.cost(quote.price().inputRate(), quote.price().outputRate(),
                                        1500, 500, BigDecimal.ZERO));
                    }
                });
        assertEquals(new BigDecimal("0.000000000001"), AiHealthUsagePolicy.cost(new BigDecimal("0.0000001"),
                new BigDecimal("0.0000002"), 1, 2, BigDecimal.ZERO));
    }

    /** 半開区間の境界で新単価に切り替え、二重定義があれば拒否する。 */
    @Test
    void switchesAtTokyoMidnight() {
        price(0, "old", "2026-01-01T00:00:00", "1");
        price(1, "new", "2027-01-01T00:00:00", "2");
        var policy = new AiHealthUsagePolicy(environment, connection(MODEL));
        var run = execution(MODEL, false);
        assertNull(policy.quote(run, NOW));
        environment.setProperty(PRICE + "valid-until", "2027-01-01T00:00:00");
        assertEquals("old", policy.quote(run, NOW.minusNanos(1)).price().version());
        assertEquals(new BigDecimal("0.004100000000"), policy.quote(run, NOW.minusNanos(1)).maximum());
        assertEquals("new", policy.quote(run, NOW).price().version());
        assertEquals(new BigDecimal("0.007100000000"), policy.quote(run, NOW).maximum());
        assertNull(policy.quote(run, NOW.plusHours(1)));
        assertNull(policy.quote(execution("other", false), NOW));
    }

    /**
     * 不適用・単価欠落・通貨・精度・制限値不正では単価を補わない。
     *
     * @param property
     *     正常な設定を置き換える項目と値
     */
    @ParameterizedTest
    @ValueSource(strings = { "prices[0].currency=JPY", "prices[0].input-rate=0", "prices[0].output-rate=-1",
            "prices[0].max-additional-usd=-1", "prices[0].version= ", "prices[0].region=other",
            "prices[0].output-rate=0.0000000000001", "prices[0].input-rate=1000000000000",
            "prices[0].valid-from=2028-01-01T00:00:00", "prices[0].valid-until=2025-01-01T00:00:00",
            "prices[0].input-rate=invalid", "prices[0].model-id=other", "manual-daily-limit=0",
            "daily-limit=0", "batch-limit=0", "max-input-tokens=0", "monthly-budget-usd=0" })
    void deniesInvalidSettings(String property) {
        price(0, "v1", "2026-01-01T00:00:00", "1");
        String[] parts = property.split("=");
        environment.setProperty("ai-health.usage." + parts[0], parts[1]);
        assertNull(new AiHealthUsagePolicy(environment, connection(MODEL)).quote(execution(MODEL, false), NOW));
    }

    /** 通信無効、スタブ、実通信設定の不在を区別する。 */
    @Test
    void separatesStubAndDisabledModes() {
        var policy = new AiHealthUsagePolicy(environment, Optional.empty());
        var real = execution(MODEL, false);
        var stub = execution(MODEL, true);
        assertNull(policy.quote(real, NOW));
        assertNull(new AiHealthUsagePolicy(environment, connection(MODEL)).quote(real, NOW));
        assertNull(policy.quote(stub, NOW));
        environment.setProperty("aws.bedrock.stubflag", "true");
        assertNull(policy.quote(real, NOW));
        assertEquals(BigDecimal.ZERO, policy.quote(stub, NOW).maximum());
        environment.setProperty("aws.bedrock.enabled", "false");
        assertNull(policy.quote(stub, NOW));
        environment.setProperty("aws.bedrock.enabled", "true");
        environment.setProperty("aws.bedrock.max-tokens", "0");
        assertNull(policy.quote(stub, NOW));
        assertNull(policy.quote(null, NOW));
    }

    /** 出力制限が未設定の場合も既定値を補わず生成だけを停止する。 */
    @Test
    void requiresOutputLimit() {
        var incomplete = new MockEnvironment().withProperty("aws.bedrock.enabled", "true")
                .withProperty("aws.bedrock.stubflag", "true");
        var policy = new AiHealthUsagePolicy(incomplete, Optional.empty());
        assertNull(policy.quote(execution(MODEL, true), NOW));
        incomplete.withProperty("ai-health.usage.max-input-tokens", "1")
                .withProperty("ai-health.usage.batch-limit", "1");
        assertNull(policy.quote(execution(MODEL, true), NOW));
    }

    /**
     * 同一経路の料金履歴を追加する。
     *
     * @param index
     *     設定の順番
     * @param version
     *     料金版
     * @param from
     *     適用開始日時
     * @param input
     *     入力単価
     */
    private void price(int index, String version, String from, String input) {
        String key = "ai-health.usage.prices[" + index + "].";
        environment.withProperty(key + "model-id", MODEL).withProperty(key + "region", "ap-northeast-1")
                .withProperty(key + "currency", "USD").withProperty(key + "version", version)
                .withProperty(key + "input-rate", input).withProperty(key + "output-rate", "1")
                .withProperty(key + "max-additional-usd", "0.0001").withProperty(key + "valid-from", from);
    }

    /**
     * 実通信を行わず設定だけを渡す。
     *
     * @param model
     *     推論先
     * @return 通信設定
     */
    private Optional<BedrockProperties> connection(String model) {
        return Optional.of(new BedrockProperties(3000, 25000, 30000, 35000, 1, 1000, model, null));
    }

    /**
     * 時刻を固定した本体の実行条件を用意する。
     *
     * @param model
     *     推論先
     * @param stub
     *     スタブの有無
     * @return 本体の実行条件
     */
    private AiHealthExecution execution(String model, boolean stub) {
        return new AiHealthExecution("WEEKLY", NOW.toLocalDate(), 1, null, model, "ap-northeast-1",
                stub, NOW.plusHours(1));
    }
}
