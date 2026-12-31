package jp.co.ha.common.aws;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.log.LogMessageFactory;
import software.amazon.awssdk.core.exception.ApiCallTimeoutException;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClientBuilder;
import software.amazon.awssdk.services.bedrockruntime.model.AccessDeniedException;
import software.amazon.awssdk.services.bedrockruntime.model.BedrockRuntimeException;
import software.amazon.awssdk.services.bedrockruntime.model.ContentBlock;
import software.amazon.awssdk.services.bedrockruntime.model.ConversationRole;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseOutput;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseRequest;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseResponse;
import software.amazon.awssdk.services.bedrockruntime.model.ModelTimeoutException;
import software.amazon.awssdk.services.bedrockruntime.model.ResourceNotFoundException;
import software.amazon.awssdk.services.bedrockruntime.model.ServiceUnavailableException;
import software.amazon.awssdk.services.bedrockruntime.model.ThrottlingException;
import software.amazon.awssdk.services.bedrockruntime.model.ValidationException;

/**
 * SDK の境界で送受信の変換と機密情報を含まない例外契約を検証する。
 *
 * @version 1.0.0
 */
public class AwsBedrockComponentTest {

    /** 例外の原因やログに残してはならない検査用文字列 */
    private static final String SECRET = "private-test-marker";
    /** 推論プロファイルを指定する架空の要求 */
    private static final BedrockRequest REQUEST = new BedrockRequest(
            "jp.amazon.nova-2-lite-v1:0", "system-" + SECRET, "user-" + SECRET, 800, 0.2f);
    /** 通信や認証が不要な経路を検出するモック */
    private final AwsAuthComponent authComponent = mock(AwsAuthComponent.class);
    /** リージョンを指定する既存の共通設定 */
    private final AwsProperties settings = mock(AwsProperties.class);
    /** 実通信を防ぐ SDK の代替 */
    private final BedrockRuntimeClient client = mock(BedrockRuntimeClient.class);
    /** 検証対象の通信部品 */
    private final AwsBedrockComponent bedrockComponent = new AwsBedrockComponent(
            settings, authComponent,
            new BedrockProperties(3000, 25000, 30000, 35000, 1, 1000, REQUEST.modelId(), REQUEST.temperature()));

    /**
     * システム文とユーザーの発言を分離し、複数ブロックを順番と種類が分かる形で返す。
     *
     * @throws SystemException
     *     模擬応答を取得できない場合
     */
    @Test
    void preservesBlocksAndUsageEvenWhenGenerationIsIncomplete() throws SystemException {
        var response = ConverseResponse.builder().stopReason("max_tokens")
                .output(ConverseOutput.fromMessage(message -> message.content(
                        ContentBlock.fromText("first-" + SECRET),
                        ContentBlock.fromToolUse(tool -> tool.name("ignored")),
                        ContentBlock.fromText("last"))))
                .usage(usage -> usage.inputTokens(12).outputTokens(7).totalTokens(19)).build();
        when(client.converse(any(ConverseRequest.class))).thenReturn(response);
        try (var clients = mockClient()) {
            var result = bedrockComponent.converse(REQUEST);
            var sent = ArgumentCaptor.forClass(ConverseRequest.class);
            verify(client).converse(sent.capture());
            var request = sent.getValue();
            assertEquals(REQUEST.modelId(), request.modelId());
            assertEquals(1, request.system().size());
            assertEquals(REQUEST.systemPrompt(), request.system().getFirst().text());
            assertEquals(1, request.messages().size());
            var message = request.messages().getFirst();
            assertEquals(ConversationRole.USER, message.role());
            assertEquals(List.of(ContentBlock.fromText(REQUEST.userMessage())), message.content());
            assertEquals(800, request.inferenceConfig().maxTokens());
            assertEquals(0.2f, request.inferenceConfig().temperature());
            assertEquals("max_tokens", result.stopReason());
            assertEquals(12, result.inputTokens());
            assertEquals(7, result.outputTokens());
            assertEquals(19, result.totalTokens());
            assertFalse(bedrockComponent.stub());
            assertFalse(result.stub());
            assertTrue(result.hasValidUsage());
            var usage = result.withoutContent();
            assertTrue(usage.blocks().isEmpty());
            assertEquals("max_tokens", usage.stopReason());
            assertEquals(19, usage.totalTokens());
            assertTrue(usage.hasValidUsage());
            assertEquals("first-" + SECRET + "last", result.text());
            assertEquals(List.of(new BedrockResponse.Block("TEXT", "first-" + SECRET),
                    new BedrockResponse.Block("TOOL_USE", null),
                    new BedrockResponse.Block("TEXT", "last")), result.blocks());
            for (var dto : List.of(REQUEST, result, result.blocks().getFirst())) {
                assertFalse(dto.toString().contains(SECRET));
                assertFalse(LogMessageFactory.toString(dto).contains(SECRET));
            }
        }
    }

    /** 未報告の合計と、負数や桁あふれによる合計の矛盾を区別する。 */
    @Test
    void separatesChargeableUsageFromUnknownTotals() {
        assertTrue(new BedrockResponse(List.of(), null, 10, 0, null, null, false).hasValidUsage());
        for (var response : List.of(new BedrockResponse(List.of(), null, null, 0, 0, null, false),
                new BedrockResponse(List.of(), null, 0, null, 0, null, false),
                new BedrockResponse(List.of(), null, -1, 1, 0, null, false),
                new BedrockResponse(List.of(), null, 1, -1, 0, null, false),
                new BedrockResponse(List.of(), null, Integer.MAX_VALUE, 1, Integer.MIN_VALUE, null, false))) {
            assertFalse(response.hasValidUsage());
        }
    }

    /**
     * 返却本文がない場合でも停止理由と既知の使用量を失わず、欠損値をゼロで補わない。
     *
     * @throws SystemException
     *     模擬応答を取得できない場合
     */
    @Test
    void returnsEmptyTextAndDistinguishesMissingUsageFromZero() throws SystemException {
        when(client.converse(any(ConverseRequest.class))).thenReturn(
                ConverseResponse.builder().stopReason("future_reason")
                        .usage(usage -> usage.outputTokens(0)).build(),
                ConverseResponse.builder().output(ConverseOutput.builder().build()).build(),
                ConverseResponse.builder().output(ConverseOutput.fromMessage(m -> m.content(List.of())))
                        .build());
        try (var clients = mockClient()) {
            var empty = bedrockComponent.converse(REQUEST);
            assertEquals("future_reason", empty.stopReason());
            assertEquals("", empty.text());
            assertEquals(0, empty.outputTokens());
            assertNull(empty.inputTokens());
            assertNull(empty.totalTokens());
            assertNull(empty.requestId());
            assertTrue(bedrockComponent.converse(REQUEST).blocks().isEmpty());
            var missing = bedrockComponent.converse(REQUEST);
            assertEquals("", missing.text());
            assertNull(missing.stopReason());
            assertNull(missing.outputTokens());
            verify(authComponent).getProvider();
        }
    }

    /**
     * 事前に判別できる不正な要求では認証情報も取得しない。
     */
    @Test
    void rejectsInvalidRequestsBeforeAuthentication() {
        assertThrows(SystemException.class, () -> bedrockComponent.converse(null));
        for (var invalid : List.of(
                new BedrockRequest(" ", "s", "u", 1, REQUEST.temperature()),
                new BedrockRequest("amazon.nova-lite-v1:0", "s", "u", 1, REQUEST.temperature()),
                new BedrockRequest(REQUEST.modelId(), "s", "u", 1, 0.5f),
                new BedrockRequest(REQUEST.modelId(), null, "u", 1, REQUEST.temperature()),
                new BedrockRequest(REQUEST.modelId(), "s", " ", 1, REQUEST.temperature()),
                new BedrockRequest(REQUEST.modelId(), "s", "u", 0, REQUEST.temperature()),
                new BedrockRequest(REQUEST.modelId(), "s", "u", 1001, REQUEST.temperature()),
                new BedrockRequest(REQUEST.modelId(), "s", "u", 1, -0.1f),
                new BedrockRequest(REQUEST.modelId(), "s", "u", 1, Float.NaN),
                new BedrockRequest(REQUEST.modelId(), "s", "u", 1, 1.1f))) {
            var error = assertThrows(SystemException.class, () -> bedrockComponent.converse(invalid));
            assertSame(CommonErrorCode.AWS_BEDROCK_CONFIGURATION_ERROR, error.getErrorCode());
        }
        verifyNoInteractions(authComponent);
    }

    /** 不正な上限やタイムアウトの大小関係を、SDK の生成前に検出する。 */
    @Test
    void rejectsUnsafeSettingsBeforeAuthentication() {
        String modelId = REQUEST.modelId();
        Float temperature = REQUEST.temperature();
        for (var invalid : List.of(new BedrockProperties(0, 2, 3, 4, 1, 1000, modelId, temperature),
                new BedrockProperties(1, -1, 3, 4, 1, 1000, modelId, temperature),
                new BedrockProperties(1, 4, 3, 4, 1, 1000, modelId, temperature),
                new BedrockProperties(1, 2, 5, 4, 1, 1000, modelId, temperature),
                new BedrockProperties(1, 2, 3, 4, 0, 1000, modelId, temperature),
                new BedrockProperties(1, 2, 3, 4, 4, 1000, modelId, temperature),
                new BedrockProperties(1, 2, 3, 4, 1, 0, modelId, temperature))) {
            var component = new AwsBedrockComponent(settings, authComponent, invalid);
            var error = assertThrows(SystemException.class, () -> component.converse(REQUEST));
            assertSame(CommonErrorCode.AWS_BEDROCK_CONFIGURATION_ERROR, error.getErrorCode());
        }
        verifyNoInteractions(authComponent);
    }

    /** クライアントの初期化に失敗しても認証情報や例外の原因を外へ渡さない。 */
    @Test
    void rejectsCredentialProviderFailure() {
        when(settings.region()).thenReturn(Region.AP_NORTHEAST_1);
        when(authComponent.getProvider()).thenThrow(SdkClientException.create(SECRET));
        var error = assertThrows(SystemException.class, () -> bedrockComponent.converse(REQUEST));
        verify(authComponent).getProvider();
        assertSame(CommonErrorCode.AWS_BEDROCK_CONFIGURATION_ERROR, error.getErrorCode());
        assertNull(error.getCause());
        assertFalse(error.getDetail().contains(SECRET));
    }

    /**
     * 例外本文・原因を残さず、再試行可能な拒否と結果不明を区別する。
     *
     * @param failure
     *     SDK の例外
     * @param expected
     *     呼び出し元へ渡すエラーコード
     */
    @ParameterizedTest
    @MethodSource("failures")
    void translatesWithoutExposingSdkErrors(RuntimeException failure, CommonErrorCode expected) {
        when(client.converse(any(ConverseRequest.class))).thenThrow(failure);
        try (var clients = mockClient()) {
            var error = assertThrows(SystemException.class, () -> bedrockComponent.converse(REQUEST));
            assertSame(expected, error.getErrorCode());
            assertNull(error.getCause());
            assertFalse(error.getDetail().contains(SECRET));
            assertFalse(error.toString().contains(SECRET));
            verify(client).converse(any(ConverseRequest.class));
        }
    }

    /**
     * SDK のファクトリーをテスト専用のクライアントに差し替える。
     *
     * @return テスト終了時に解除する静的モック
     */
    private MockedStatic<BedrockRuntimeClient> mockClient() {
        var builder = mock(BedrockRuntimeClientBuilder.class, RETURNS_SELF);
        when(builder.build()).thenReturn(client);
        var clients = mockStatic(BedrockRuntimeClient.class);
        clients.when(BedrockRuntimeClient::builder).thenReturn(builder);
        return clients;
    }

    /**
     * 明示的な拒否と、受理の有無が分からない失敗を用意する。
     *
     * @return SDK 例外と分類の組
     */
    private static Stream<Arguments> failures() {
        var config = CommonErrorCode.AWS_BEDROCK_CONFIGURATION_ERROR;
        var unknown = CommonErrorCode.AWS_BEDROCK_RESULT_UNKNOWN;
        return Stream.of(
                Arguments.of(AccessDeniedException.builder().message(SECRET).build(), config),
                Arguments.of(ValidationException.builder().message(SECRET).build(), config),
                Arguments.of(ResourceNotFoundException.builder().message(SECRET).build(), config),
                Arguments.of(ThrottlingException.builder().message(SECRET).build(),
                        CommonErrorCode.AWS_BEDROCK_THROTTLED),
                Arguments.of(BedrockRuntimeException.builder().statusCode(403).message(SECRET).build(), config),
                Arguments.of(ModelTimeoutException.builder().message(SECRET).build(), unknown),
                Arguments.of(ServiceUnavailableException.builder().message(SECRET).build(), unknown),
                Arguments.of(BedrockRuntimeException.builder().message(SECRET).build(), unknown),
                Arguments.of(ApiCallTimeoutException.create(35000), unknown),
                Arguments.of(SdkClientException.create(SECRET), unknown));
    }
}
