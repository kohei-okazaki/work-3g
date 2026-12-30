package jp.co.ha.common.aws;

import static jp.co.ha.common.exception.CommonErrorCode.AWS_BEDROCK_CONFIGURATION_ERROR;
import static jp.co.ha.common.exception.CommonErrorCode.AWS_BEDROCK_RESULT_UNKNOWN;
import static jp.co.ha.common.exception.CommonErrorCode.AWS_BEDROCK_THROTTLED;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

import jakarta.annotation.PreDestroy;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Profile;
import org.springframework.util.StringUtils;

import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.exception.SystemException;
import software.amazon.awssdk.http.apache5.Apache5HttpClient;
import software.amazon.awssdk.retries.StandardRetryStrategy;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.AccessDeniedException;
import software.amazon.awssdk.services.bedrockruntime.model.BedrockRuntimeException;
import software.amazon.awssdk.services.bedrockruntime.model.ContentBlock;
import software.amazon.awssdk.services.bedrockruntime.model.ConversationRole;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseRequest;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseResponse;
import software.amazon.awssdk.services.bedrockruntime.model.Message;
import software.amazon.awssdk.services.bedrockruntime.model.ResourceNotFoundException;
import software.amazon.awssdk.services.bedrockruntime.model.SystemContentBlock;
import software.amazon.awssdk.services.bedrockruntime.model.ThrottlingException;
import software.amazon.awssdk.services.bedrockruntime.model.ValidationException;

/**
 * Amazon Bedrock Runtime の同期 Converse を実行し、SDK の入出力と例外を共通契約に変換する。
 *
 * @version 1.0.0
 */
@Profile("(local | dev) & !test & !ci")
@ConditionalOnMissingClass("org.junit.jupiter.api.Test")
@ConditionalOnProperty(prefix = "aws.bedrock", name = "enabled", havingValue = "true")
@ConditionalOnProperty(prefix = "aws.bedrock", name = "stubflag", havingValue = "false")
@Conditional(BedrockConnectionCondition.class)
@EnableConfigurationProperties(BedrockProperties.class)
public class AwsBedrockComponent implements BedrockClient {

    /** 既存の AWS リージョン設定 */
    private final AwsProperties awsProps;
    /** 実行環境別の認証情報プロバイダーの取得元 */
    private final AwsAuthComponent awsAuthComponent;
    /** 推論専用のタイムアウトと試行・出力の上限 */
    private final BedrockProperties properties;
    /** 初回送信時に生成し、以後の要求で共有するクライアント */
    private BedrockRuntimeClient client;

    /**
     * 生成時には認証情報や接続プールを取得しない。
     *
     * @param awsProps
     *     共通の AWS 設定
     * @param awsAuthComponent
     *     AWS 認証処理
     * @param properties
     *     Bedrock の通信設定
     */
    public AwsBedrockComponent(AwsProperties awsProps, AwsAuthComponent awsAuthComponent,
            BedrockProperties properties) {
        this.awsProps = awsProps;
        this.awsAuthComponent = awsAuthComponent;
        this.properties = properties;
    }

    @Override
    public BedrockResponse converse(BedrockRequest request) throws SystemException {
        if (!properties.isValid() || request == null || !properties.modelId().equals(request.modelId())
                || !StringUtils.hasText(request.systemPrompt()) || !StringUtils.hasText(request.userMessage())
                || request.maxTokens() < 1 || request.maxTokens() > properties.maxTokens()
                || !Objects.equals(properties.temperature(), request.temperature())) {
            throw failure(AWS_BEDROCK_CONFIGURATION_ERROR);
        }

        var input = ConverseRequest.builder().modelId(request.modelId())
                .system(SystemContentBlock.fromText(request.systemPrompt()))
                .messages(Message.builder().role(ConversationRole.USER)
                        .content(ContentBlock.fromText(request.userMessage())).build())
                .inferenceConfig(config -> config.maxTokens(request.maxTokens())
                        .temperature(request.temperature()))
                .build();

        var runtime = getClient();
        try {
            return toResponse(runtime.converse(input));
        } catch (ThrottlingException e) {
            throw failure(AWS_BEDROCK_THROTTLED);
        } catch (AccessDeniedException | ValidationException | ResourceNotFoundException e) {
            throw failure(AWS_BEDROCK_CONFIGURATION_ERROR);
        } catch (BedrockRuntimeException e) {
            // 認証エラーには専用の例外型を持たないものもある。タイムアウトや 503 は未受理と断定しない。
            throw failure(e.statusCode() == 401 || e.statusCode() == 403
                    ? AWS_BEDROCK_CONFIGURATION_ERROR : AWS_BEDROCK_RESULT_UNKNOWN);
        } catch (RuntimeException e) {
            // SdkClientException 等の送信中・応答読取中の失敗は、課金済みの可能性がある。
            throw failure(AWS_BEDROCK_RESULT_UNKNOWN);
        }
    }

    /** Spring の終了時に使用済みのクライアントと接続プールを解放する。 */
    @PreDestroy
    synchronized void close() {
        if (client != null) {
            client.close();
            client = null;
        }
    }

    /**
     * 同時に初回要求が来てもクライアントを一つだけ生成する。通信中はロックを保持しない。
     *
     * @return 設定済みの共有クライアント
     * @throws SystemException
     *     送信前に認証またはクライアントの初期化が失敗した場合
     */
    private synchronized BedrockRuntimeClient getClient() throws SystemException {
        if (client != null) {
            return client;
        }
        try {
            var http = Apache5HttpClient.builder()
                    .connectionTimeout(Duration.ofMillis(properties.connectionTimeout()))
                    .socketTimeout(Duration.ofMillis(properties.socketTimeout()));
            // SDK 既定の通信断・5xx 等の再試行条件は追加させず、明示的な拒否だけを許可する。
            var retry = StandardRetryStrategy.builder().useClientDefaults(false)
                    .retryOnExceptionInstanceOf(ThrottlingException.class)
                    .maxAttempts(properties.maxAttempts()).build();
            client = BedrockRuntimeClient.builder()
                    .region(awsProps.region())
                    .credentialsProvider(awsAuthComponent.getProvider())
                    .httpClientBuilder(http)
                    .overrideConfiguration(config -> config.retryStrategy(retry)
                            .apiCallAttemptTimeout(Duration.ofMillis(properties.apiCallAttemptTimeout()))
                            .apiCallTimeout(Duration.ofMillis(properties.apiCallTimeout())))
                    .build();
            return client;
        } catch (RuntimeException e) {
            throw failure(AWS_BEDROCK_CONFIGURATION_ERROR);
        }
    }

    /**
     * 使用量と終了情報を回答本文から独立して取り出す。
     *
     * @param response
     *     Converse の応答
     * @return 業務検証に必要なブロックとメタデータ
     */
    private BedrockResponse toResponse(ConverseResponse response) {
        var message = response.output() == null ? null : response.output().message();
        List<BedrockResponse.Block> blocks = message == null ? List.of()
                : message.content().stream()
                        .map(block -> new BedrockResponse.Block(block.type().name(), block.text()))
                        .toList();
        var usage = response.usage();
        var metadata = response.responseMetadata();
        return new BedrockResponse(blocks, response.stopReasonAsString(),
                usage == null ? null : usage.inputTokens(),
                usage == null ? null : usage.outputTokens(),
                usage == null ? null : usage.totalTokens(),
                metadata == null ? null : metadata.requestId(), false);
    }

    /**
     * 本文や認証情報を含み得る SDK 例外を原因に設定せず、固定のエラー区分だけを渡す。
     *
     * @param code
     *     送信結果に応じたエラーコード
     * @return ログや通知に本文が混入しない共通例外
     */
    private SystemException failure(CommonErrorCode code) {
        return new SystemException(code, code.getValue());
    }
}
