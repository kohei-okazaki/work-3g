package jp.co.ha.business.aihealth.service;

import static jp.co.ha.business.aihealth.dto.AiHealthGenerationResult.Error.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Body;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Coverage;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.GoalTiming;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.MeasurementStatus;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Metric;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Records;
import jp.co.ha.business.aihealth.service.AiHealthPromptBuilder.Prepared;
import jp.co.ha.business.aihealth.service.AiHealthUsageService.Authorization;
import jp.co.ha.business.aihealth.service.AiHealthUsageService.Permission;
import jp.co.ha.common.aws.BedrockClient;
import jp.co.ha.common.aws.BedrockProperties;
import jp.co.ha.common.aws.BedrockRequest;
import jp.co.ha.common.aws.BedrockResponse;
import jp.co.ha.common.aws.BedrockResponse.Block;
import jp.co.ha.common.aws.impl.StubBedrockClient;
import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.db.condition.AiHealthAttempt;
import tools.jackson.databind.json.JsonMapper;

/**
 * 送信許可、実通信の代替、回答と費用情報の分離を検証する。
 *
 * @version 1.0.0
 */
public class AiHealthGenerationServiceTest {

    /** 東京の試験用モデル */
    private static final String MODEL = "amazon.nova-lite-v1:0";
    /** 送信許可の確認にだけ使う架空の試行 */
    private static final AiHealthAttempt ATTEMPT = new AiHealthAttempt(987654321, 123456789, 1);
    /** テストで実通信を起動しないための代替 */
    private final BedrockClient client = mock(BedrockClient.class);
    /** 送信許可の判定だけを差し替える */
    private final AiHealthUsageService usageService = mock(AiHealthUsageService.class, CALLS_REAL_METHODS);
    /** 実使用量の保証とは独立したテスト用上界 */
    private final MockEnvironment env = new MockEnvironment()
            .withProperty("aws.bedrock.enabled", "true")
            .withProperty("aws.bedrock.model-id", MODEL)
            .withProperty("aws.bedrock.stubflag", "false")
            .withProperty("aws.bedrock.max-tokens", "1000")
            .withProperty("ai-health.usage.max-input-tokens", "3000")
            .withProperty("ai-health.input-bound.model-id", MODEL)
            .withProperty("ai-health.input-bound.prompt-version", "advice-v1")
            .withProperty("ai-health.input-bound.overhead-tokens", "64");
    /** 模擬クライアント用の実通信設定 */
    private final BedrockProperties properties = new BedrockProperties(3000, 25000, 30000, 35000, 1, 1000,
            MODEL, null);

    /** 単日・欠測をゼロや変化として送らず、スタブにも同じ回答検証を適用する。 */
    @Test
    void acceptsWeeklyAndMonthlyStub() {
        env.setProperty("aws.bedrock.stubflag", "true");
        var service = new AiHealthGenerationService(new AiHealthPromptBuilder(env, Optional.empty()),
                new AiHealthResponseValidator(), Optional.of(new StubBedrockClient()));
        for (int period : List.of(7, 30)) {
            var prepared = service.prepare(input(period)).prompt();
            assertTrue(prepared.stub());
            assertEquals(1000, prepared.outputLimit());
            var result = service.generate(authorize(prepared, Permission.STUB));
            assertNull(result.error());
            assertFalse(result.advice().summary().isBlank());
            assertNull(result.advice().exerciseAnalysis());
            assertNull(result.advice().nutritionAnalysis());
            assertNull(result.advice().goalAnalysis());
            assertTrue(result.advice().insufficientData().containsAll(List.of("運動", "食事", "健康目標")));
            assertTrue(result.usage().stub());
            assertEquals(0, result.usage().totalTokens());
            assertFalse(result.advice().toString().contains(result.advice().summary()));
        }
    }

    /**
     * 許可のない試行、別モードと使用済みの許可では通信せず、棄却時にも使用量を残す。
     *
     * @throws SystemException
     *     モック通信設定に失敗した場合
     */
    @Test
    void sendsOnceAndPreservesUsageOnRejection() throws SystemException {
        var service = service();
        var prompt = service.prepare(input(7)).prompt();
        for (var denied : List.of(Permission.CANCELLED, Permission.REBOOK, Permission.STUB)) {
            assertEquals(NOT_AUTHORIZED, service.generate(authorize(prompt, denied)).error());
        }
        assertEquals(NOT_AUTHORIZED, service.generate(null).error());
        verifyNoInteractions(client);
        var permission = authorize(prompt, Permission.SEND);
        when(client.converse(any())).thenReturn(new BedrockResponse(
                List.of(new Block("TEXT", "unvalidated-marker")), "end_turn", 777, 8, 785, "request", false));
        var result = service.generate(permission);
        assertEquals(INVALID_FORMAT, result.error());
        assertNull(result.advice());
        assertEquals("end_turn", result.usage().stopReason());
        assertEquals(777, result.usage().inputTokens());
        assertEquals(8, result.usage().outputTokens());
        assertEquals(785, result.usage().totalTokens());
        assertEquals("request", result.usage().requestId());
        assertTrue(result.usage().blocks().isEmpty());
        assertFalse(result.toString().contains("unvalidated-marker"));
        assertEquals(NOT_AUTHORIZED, service.generate(permission).error());
        verify(client).converse(any());
    }

    /**
     * 許可対象以外の識別情報や指示は送信せず、回答は内容の完全一致に依存しない。
     *
     * @throws SystemException
     *     モック通信設定に失敗した場合
     */
    @Test
    void sendsOnlyEvidenceAndAcceptsValidatedAdvice() throws SystemException {
        var service = service();
        var prepared = service.prepare(input(30)).prompt();
        when(client.converse(any())).thenAnswer(call -> {
            BedrockRequest request = call.getArgument(0);
            var data = JsonMapper.builder().build().readTree(request.userMessage());
            assertEquals(Set.of("period", "coverage", "body", "goals", "exercise", "nutrition",
                    "insufficientData"), data.propertyNames());
            assertEquals(30, data.get("period").asInt());
            assertFalse(request.userMessage().contains("987654321"));
            assertFalse(request.userMessage().contains("123456789"));
            assertFalse(request.systemPrompt().contains("61.25"));
            assertTrue(request.userMessage().contains("61.25"));
            assertTrue(request.systemPrompt().contains("nutritionAnalysis"));
            assertEquals(MODEL, request.modelId());
            assertEquals(1000, request.maxTokens());
            var sample = new StubBedrockClient().converse(request);
            return new BedrockResponse(sample.blocks(), "end_turn", 700, 120, null, "sample", false);
        });
        var result = service.generate(authorize(prepared, Permission.SEND));
        assertNull(result.error());
        assertNotNull(result.advice());
        assertFalse(result.advice().recommendations().isEmpty());
        assertNull(result.usage().totalTokens());
        assertFalse(result.usage().stub());
        verify(client).converse(any());
    }

    /** 受付前のデータ不足、上限の前後と算定不能を区別する。 */
    @Test
    void rejectsUnboundedOrOversizedInputBeforeAuthorization() {
        var service = service();
        assertEquals(INSUFFICIENT_DATA, service.prepare(null).error());
        assertEquals(INSUFFICIENT_DATA, service.prepare(input(8)).error());
        var input = input(7);
        int bound = service.prepare(input).prompt().inputBound();
        for (int offset : List.of(1, 0, -1)) {
            env.setProperty("ai-health.usage.max-input-tokens", String.valueOf(bound + offset));
            var result = service.prepare(input);
            assertEquals(offset < 0 ? INPUT_LIMIT_EXCEEDED : null, result.error());
        }
        env.setProperty("ai-health.input-bound.prompt-version", "old");
        assertEquals(INPUT_BOUND_UNKNOWN, service.prepare(input).error());
        env.setProperty("aws.bedrock.enabled", "false");
        assertEquals(MODEL_UNAVAILABLE, service.prepare(input).error());
        verifyNoInteractions(client);
    }

    /**
     * 停止時と送信モードの取り違えを実通信より前に拒否する。
     *
     * @throws SystemException
     *     モック通信の確認に失敗した場合
     */
    @Test
    void requiresMatchingModeAndSettings() throws SystemException {
        var input = input(7);
        var prompt = service().prepare(input).prompt();
        var stopped = new AiHealthGenerationService(new AiHealthPromptBuilder(env, Optional.empty()),
                new AiHealthResponseValidator(), Optional.empty());
        assertEquals(MODEL_UNAVAILABLE, stopped.prepare(input).error());
        assertEquals(MODEL_UNAVAILABLE, stopped.generate(authorize(prompt, Permission.SEND)).error());
        assertThrows(IllegalStateException.class, () -> usageService.authorize(ATTEMPT, 0, prompt));
        assertThrows(IllegalStateException.class, () -> usageService.authorize(ATTEMPT, 1, null));
        assertEquals(MODEL, prompt.modelId());
        assertEquals("advice-v1", prompt.version());
        int bytes = prompt.request.userMessage().getBytes(StandardCharsets.UTF_8).length
                + prompt.request.systemPrompt().getBytes(StandardCharsets.UTF_8).length;
        assertEquals(bytes + 64, prompt.inputBound());
        env.setProperty("aws.bedrock.stubflag", "true");
        assertEquals(MODEL_UNAVAILABLE, service().prepare(input).error());
        var stub = new AiHealthPromptBuilder(env, Optional.empty()).prepare(input).prompt();
        var authorization = authorize(stub, Permission.STUB);
        assertEquals(Permission.STUB, authorization.permission());
        assertEquals(MODEL_UNAVAILABLE, service().generate(authorization).error());
        verify(client, never()).converse(any());
    }

    /** 算定根拠・上限に不備があるときは予約可能な値を渡さない。 */
    @Test
    void rejectsUnverifiedModelsAndInvalidLimits() {
        var input = input(30);
        var service = service();
        env.setProperty("ai-health.input-bound.overhead-tokens", "0");
        assertEquals(INPUT_BOUND_UNKNOWN, service.prepare(input).error());
        env.setProperty("ai-health.input-bound.overhead-tokens", "20");
        env.setProperty("ai-health.input-bound.model-id", "different");
        assertEquals(INPUT_BOUND_UNKNOWN, service.prepare(input).error());
        env.setProperty("aws.bedrock.model-id", " ");
        assertEquals(MODEL_UNAVAILABLE, service.prepare(input).error());
        env.setProperty("aws.bedrock.model-id", "global.amazon.nova-2-lite-v1:0");
        assertEquals(MODEL_UNAVAILABLE, service.prepare(input).error());
        env.setProperty("aws.bedrock.model-id", MODEL);
        for (String value : List.of("invalid", "0", "2000")) {
            env.setProperty("aws.bedrock.max-tokens", value);
            assertEquals(MODEL_UNAVAILABLE, service.prepare(input).error());
        }
        env.setProperty("aws.bedrock.max-tokens", "1000");
        env.setProperty("ai-health.usage.max-input-tokens", "0");
        assertEquals(MODEL_UNAVAILABLE, service.prepare(input).error());
        verifyNoInteractions(client);
    }

    /** 未設定の上限や付加分で暗黙の予約値を作らない。 */
    @Test
    void stopsWhenLimitsAreMissing() {
        var settings = new MockEnvironment().withProperty("aws.bedrock.enabled", "true")
                .withProperty("aws.bedrock.stubflag", "false");
        var builder = new AiHealthPromptBuilder(settings, Optional.of(properties));
        var input = input(7);
        assertEquals(MODEL_UNAVAILABLE, builder.prepare(input).error());
        settings.setProperty("aws.bedrock.model-id", MODEL);
        assertEquals(MODEL_UNAVAILABLE, builder.prepare(input).error());
        settings.setProperty("aws.bedrock.max-tokens", "1000");
        assertEquals(MODEL_UNAVAILABLE, builder.prepare(input).error());
        settings.setProperty("ai-health.usage.max-input-tokens", "3000");
        assertEquals(INPUT_BOUND_UNKNOWN, builder.prepare(input).error());
    }

    /** 対象日なし、指標なし、巨大な指数など送信できない値を準備段階で拒否する。 */
    @Test
    void rejectsEmptyAndUnrepresentableMeasurements() {
        var source = input(7);
        var service = service();
        for (int days : List.of(0, 8)) {
            var records = new Records(days, BigDecimal.ZERO, 0, null);
            var coverage = new Coverage(records, null, null, GoalTiming.NOT_SET);
            var value = new AiHealthAnalysisInput(7, coverage, source.body(), null, null, null);
            assertEquals(INSUFFICIENT_DATA, service.prepare(value).error());
        }
        var none = new Body(null, null, null, null, null);
        var empty = new AiHealthAnalysisInput(7, source.coverage(), none, null, null, null);
        assertEquals(INSUFFICIENT_DATA, service.prepare(empty).error());
        for (var value : List.of(new BigDecimal("1E+9999"), new BigDecimal("1E-9999"),
                new BigDecimal("1000000000000000000000000"))) {
            var metric = new Metric(MeasurementStatus.SINGLE_DAY, 1, 0, value, value, null, null, null, null);
            var input = new AiHealthAnalysisInput(7, source.coverage(), new Body(metric, null, null, null, null),
                    null, null, null);
            assertEquals(INSUFFICIENT_DATA, service.prepare(input).error());
        }
        verifyNoInteractions(client);
    }

    /**
     * 例外の詳細を呼出元に残さず再試行しない。
     *
     * @throws SystemException
     *     モック通信設定に失敗した場合
     */
    @Test
    void distinguishesTransportFailures() throws SystemException {
        var service = service();
        for (var code : List.of(CommonErrorCode.AWS_BEDROCK_CONFIGURATION_ERROR,
                CommonErrorCode.AWS_BEDROCK_THROTTLED, CommonErrorCode.AWS_BEDROCK_RESULT_UNKNOWN)) {
            doThrow(new SystemException(code, "secret-marker")).when(client).converse(any());
            var result = service.generate(authorize(service.prepare(input(7)).prompt(), Permission.SEND));
            assertEquals(switch (code) {
            case AWS_BEDROCK_CONFIGURATION_ERROR -> MODEL_UNAVAILABLE;
            case AWS_BEDROCK_THROTTLED -> COMMUNICATION_FAILED;
            default -> RESULT_UNKNOWN;
            }, result.error());
            assertNull(result.usage());
            assertFalse(result.toString().contains("secret-marker"));
        }
        verify(client, times(3)).converse(any());
    }

    /**
     * 実通信の境界だけをモックにする。
     *
     * @return 試験対象
     */
    private AiHealthGenerationService service() {
        return new AiHealthGenerationService(new AiHealthPromptBuilder(env, Optional.of(properties)),
                new AiHealthResponseValidator(), Optional.of(client));
    }

    /**
     * #1401 の判定に準備済み要求を結び付ける。
     *
     * @param prompt
     *     準備済み要求
     * @param permission
     *     模擬判定
     * @return 一度だけ使える判定結果
     */
    private Authorization authorize(Prepared prompt, Permission permission) {
        long generation = prompt.stub() ? 0 : 1;
        doReturn(permission).when(usageService).authorize(ATTEMPT, generation);
        return usageService.authorize(ATTEMPT, generation, prompt);
    }

    /**
     * 一日だけ測定した架空の集計を作る。
     *
     * @param period
     *     分析日数
     * @return 最低限の健康記録
     */
    private AiHealthAnalysisInput input(int period) {
        var empty = new Records(0, BigDecimal.ZERO, 0, null);
        var coverage = new Coverage(new Records(1, BigDecimal.TEN, 0, null), empty, empty, GoalTiming.NOT_SET);
        var weight = new BigDecimal("61.25");
        var metric = new Metric(MeasurementStatus.SINGLE_DAY, 1, 0, weight, weight, null, null, weight, weight);
        var missing = new Metric(MeasurementStatus.NO_RECORD, 0, 0, null, null, null, null, null, null);
        return new AiHealthAnalysisInput(period, coverage, new Body(metric, missing, missing, missing, missing),
                null, null, null);
    }
}
