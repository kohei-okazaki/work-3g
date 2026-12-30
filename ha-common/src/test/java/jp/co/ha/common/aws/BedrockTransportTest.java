package jp.co.ha.common.aws;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.exception.SystemException;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.AbortableInputStream;
import software.amazon.awssdk.http.ExecutableHttpRequest;
import software.amazon.awssdk.http.HttpExecuteRequest;
import software.amazon.awssdk.http.HttpExecuteResponse;
import software.amazon.awssdk.http.SdkHttpClient;
import software.amazon.awssdk.http.SdkHttpResponse;
import software.amazon.awssdk.http.apache5.Apache5HttpClient;
import software.amazon.awssdk.regions.Region;
import tools.jackson.databind.json.JsonMapper;

/**
 * HTTP 層を差し替え、実際の SDK による要求の変換・例外判定・総試行回数を検証する。
 *
 * @version 1.0.0
 */
@ExtendWith(OutputCaptureExtension.class)
public class BedrockTransportTest {

    /** 温度を送らないモデルへのテスト要求 */
    private static final BedrockRequest REQUEST = new BedrockRequest(
            "amazon.nova-lite-v1:0", "test-system", "test-user", 1000, null);
    /** ネットワークに出さず送信回数を数える HTTP クライアント */
    private final SdkHttpClient http = mock(SdkHttpClient.class);
    /** 各試行に対して応答または通信断を返すモック */
    private final ExecutableHttpRequest exchange = mock(ExecutableHttpRequest.class);
    /** Apache の実装を生成させないための差し替え */
    private MockedStatic<Apache5HttpClient> clients;
    /** テストごとに終了する通信部品 */
    private AwsBedrockComponent bedrockComponent;

    /** SDK の要求が外部に送られないよう、専用の HTTP モックを設定する。 */
    @BeforeEach
    void replaceTransport() {
        clients = mockStatic(Apache5HttpClient.class);
        var builder = mock(Apache5HttpClient.Builder.class, RETURNS_SELF);
        clients.when(Apache5HttpClient::builder).thenReturn(builder);
        when(builder.buildWithDefaults(any())).thenReturn(http);
        when(http.prepareRequest(any())).thenReturn(exchange);
    }

    /**
     * モックを解除し、要求や例外の検査用文字列がログに含まれないことを確認する。
     *
     * @param output
     *     テスト中の標準出力と標準エラー
     */
    @AfterEach
    void closeTransport(CapturedOutput output) {
        try {
            if (bedrockComponent != null) {
                bedrockComponent.close();
            }
        } finally {
            clients.close();
        }
        for (String marker : new String[] { REQUEST.systemPrompt(), REQUEST.userMessage(),
                "private-test-marker", "test-secret-key", "private-answer" }) {
            assertFalse(output.getAll().contains(marker));
        }
    }

    /**
     * SDK が受け取った AWS リクエスト ID と応答本文を返し、非対応の推論項目は送信しない。
     *
     * @throws IOException
     *     模擬要求の読取失敗時
     * @throws SystemException
     *     模擬応答の取得失敗時
     */
    @Test
    void readsRequestIdAndOmitsUnsetTemperature() throws IOException, SystemException {
        configure(1);
        when(exchange.call()).thenReturn(response(200, """
                {"output":{"message":{"role":"assistant","content":[{"text":"private-answer"}]}},
                 "stopReason":"end_turn","usage":{"inputTokens":20,"outputTokens":3,"totalTokens":23}}
                """));
        var result = bedrockComponent.converse(REQUEST);
        assertEquals("test-request-id", result.requestId());
        assertEquals("private-answer", result.text());
        assertEquals("end_turn", result.stopReason());
        assertEquals(23, result.totalTokens());
        var sent = ArgumentCaptor.forClass(HttpExecuteRequest.class);
        verify(http).prepareRequest(sent.capture());
        assertTrue(sent.getValue().httpRequest().encodedPath().endsWith("/converse"));
        try (var body = sent.getValue().contentStreamProvider().orElseThrow().newStream()) {
            String json = new String(body.readAllBytes(), StandardCharsets.UTF_8);
            assertFalse(json.contains("temperature"));
            assertTrue(json.contains("\"maxTokens\":1000"));
        }
    }

    /**
     * 回答を業務側で検証できるよう、不足・不正・空・途中終了でも受信内容を保持して再送しない。
     *
     * @param text
     *     テスト専用の回答
     * @param reason
     *     通常完了または途中終了
     * @throws IOException
     *     HTTP モックを設定できない場合
     * @throws SystemException
     *     模擬応答の取得失敗時
     */
    @ParameterizedTest
    @MethodSource("sampleAnswers")
    void preservesAnswerForValidation(String text, String reason) throws IOException, SystemException {
        configure(1);
        String content = JsonMapper.builder().build().writeValueAsString(text);
        when(exchange.call()).thenReturn(response(200, """
                {"output":{"message":{"role":"assistant","content":[{"text":%s}]}},
                 "stopReason":"%s","usage":{"inputTokens":20,"outputTokens":3,"totalTokens":23}}
                """.formatted(content, reason)));
        var result = bedrockComponent.converse(REQUEST);
        assertEquals(text, result.text());
        assertEquals(reason, result.stopReason());
        assertEquals(23, result.totalTokens());
        verify(exchange).call();
    }

    /**
     * SDK が標準で再試行するエラーでも、明示的なスロットリング拒否だけが再試行対象となる。
     *
     * @param status
     *     HTTP ステータス
     * @param type
     *     Bedrock のエラー名
     * @param attempts
     *     初回を含む最大試行回数
     * @param expected
     *     実際に送信する回数
     * @param code
     *     呼び出し元に返すエラーコード
     * @throws IOException
     *     HTTP モックを設定できない場合
     */
    @ParameterizedTest
    @CsvSource({
            "429, ThrottlingException, 1, 1, AWS_BEDROCK_THROTTLED",
            "429, ThrottlingException, 2, 2, AWS_BEDROCK_THROTTLED",
            "429, ModelNotReadyException, 3, 1, AWS_BEDROCK_RESULT_UNKNOWN",
            "503, ServiceUnavailableException, 3, 1, AWS_BEDROCK_RESULT_UNKNOWN",
            "500, InternalServerException, 3, 1, AWS_BEDROCK_RESULT_UNKNOWN",
            "408, ModelTimeoutException, 3, 1, AWS_BEDROCK_RESULT_UNKNOWN",
            "403, AccessDeniedException, 3, 1, AWS_BEDROCK_CONFIGURATION_ERROR" })
    void onlyRetriesExplicitThrottling(int status, String type, int attempts, int expected,
            CommonErrorCode code) throws IOException {
        configure(attempts);
        when(exchange.call()).thenAnswer(invocation -> response(status,
                "{\"__type\":\"" + type + "\",\"message\":\"private-test-marker\"}"));
        var error = assertThrows(SystemException.class, () -> bedrockComponent.converse(REQUEST));
        assertSame(code, error.getErrorCode());
        assertNull(error.getCause());
        verify(exchange, times(expected)).call();
    }

    /**
     * 応答待ちのタイムアウトでは受理済みの可能性があるので再送しない。
     *
     * @throws IOException
     *     HTTP モックを設定できない場合
     */
    @Test
    void doesNotResendAfterSocketTimeout() throws IOException {
        configure(3);
        when(exchange.call()).thenThrow(new SocketTimeoutException("private-test-marker"));
        var error = assertThrows(SystemException.class, () -> bedrockComponent.converse(REQUEST));
        assertSame(CommonErrorCode.AWS_BEDROCK_RESULT_UNKNOWN, error.getErrorCode());
        assertNull(error.getCause());
        verify(exchange).call();
    }

    /**
     * 開発環境の設定に異常応答を公開せず、テストの HTTP モックで再現する。
     *
     * @return 回答と停止理由の組
     */
    private static Stream<Arguments> sampleAnswers() {
        return Stream.of(
                Arguments.of("""
                        {"summary":"記録が限られています。","bodyAnalysis":"変化は判断できません。",
                         "goalAnalysis":null,"exerciseAnalysis":null,"nutritionAnalysis":null,
                         "recommendations":["記録を続けましょう。"],"precautions":[],
                         "insufficientData":["健康目標","運動","食事・栄養"]}""", "end_turn"),
                Arguments.of("{invalid}", "end_turn"),
                Arguments.of("", "end_turn"),
                Arguments.of("{", "max_tokens"));
    }

    /**
     * 端末や実環境の認証情報を参照せずに SDK の処理を通す。
     *
     * @param attempts
     *     設定する試行上限
     */
    private void configure(int attempts) {
        var settings = mock(AwsProperties.class);
        when(settings.region()).thenReturn(Region.AP_NORTHEAST_1);
        var auth = mock(AwsAuthComponent.class);
        when(auth.getProvider()).thenReturn(StaticCredentialsProvider.create(
                AwsBasicCredentials.create("test-access-key", "test-secret-key")));
        bedrockComponent = new AwsBedrockComponent(settings, auth,
                new BedrockProperties(3000, 25000, 30000, 35000, attempts, 1000, REQUEST.modelId(), null));
    }

    /**
     * SDK のパーサーに渡すテスト用レスポンスを試行ごとに作る。
     *
     * @param status
     *     HTTP ステータス
     * @param body
     *     模擬応答の JSON
     * @return リクエスト ID 付きの HTTP 応答
     */
    private HttpExecuteResponse response(int status, String body) {
        return HttpExecuteResponse.builder()
                .response(SdkHttpResponse.builder().statusCode(status)
                        .putHeader("Content-Type", "application/json")
                        .putHeader("x-amzn-requestid", "test-request-id").build())
                .responseBody(AbortableInputStream.create(
                        new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8))))
                .build();
    }
}
