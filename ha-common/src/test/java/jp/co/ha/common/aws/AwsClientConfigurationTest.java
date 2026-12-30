package jp.co.ha.common.aws;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.lang.reflect.UndeclaredThrowableException;
import java.time.Duration;
import java.util.function.Function;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.test.util.ReflectionTestUtils;

import freemarker.template.Configuration;
import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.system.SystemProperties;
import jp.co.ha.common.system.SystemProperties.Environment;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.awscore.AwsClient;
import software.amazon.awssdk.http.SdkHttpClient;
import software.amazon.awssdk.http.apache5.Apache5HttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.ses.SesClient;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.ssm.SsmClient;
import tools.jackson.databind.json.JsonMapper;

/**
 * AWSとの通信を行わず、サービスクライアントの構築設定と失敗時の例外を検証する。
 *
 * @version 1.0.0
 */
public class AwsClientConfigurationTest {

    /** サービス間や接続・ソケット間の取り違えを検出するため、別々のタイムアウトを設定する。 */
    private static final AwsProperties SETTINGS = new AwsProperties(Region.AP_NORTHEAST_1,
            "unit-bucket",
            1100, 1200, 2100, 2200, false, "unit.fifo", 3100, 3200, 4100, 4200);

    /** 共通設定で SDK のデバッグ出力と HTTP の本文・ヘッダー出力を抑止する。 */
    @Test
    void protectsSdkAndHttpLogs() {
        new ApplicationContextRunner().withInitializer(new ConfigDataApplicationContextInitializer())
                .withPropertyValues("spring.config.location=classpath:/common.yml")
                .run(context -> {
                    var env = context.getEnvironment();
                    assertEquals("WARN", env.getProperty("logging.level.software.amazon.awssdk"));
                    assertEquals("OFF", env.getProperty("logging.level.org.apache.hc.client5.http.wire"));
                    assertEquals("OFF", env.getProperty("logging.level.org.apache.hc.client5.http.headers"));
                });
    }

    /** 明示的に実通信を選んだときだけ設定を読み、初回利用から Spring 終了まで接続を共有する。 */
    @Test
    void managesBedrockClientLifecycle() {
        var auth = mock(AwsAuthComponent.class);
        when(auth.getProvider()).thenReturn(StaticCredentialsProvider.create(
                AwsBasicCredentials.create("test-access-key", "test-secret-key")));
        var http = mock(SdkHttpClient.class);
        var builder = mock(Apache5HttpClient.Builder.class, RETURNS_SELF);
        when(builder.buildWithDefaults(any())).thenReturn(http);
        try (var clients = mockStatic(Apache5HttpClient.class)) {
            clients.when(Apache5HttpClient::builder).thenReturn(builder);
            bedrockContext(auth).withPropertyValues("aws.bedrock.enabled=true",
                    "aws.bedrock.stubflag=false", "aws.bedrock.connection.timeout=5100",
                    "aws.bedrock.socket.timeout=5200", "aws.bedrock.api-call-attempt-timeout=6000",
                    "aws.bedrock.api-call-timeout=8000", "aws.bedrock.max-attempts=2",
                    "aws.bedrock.max-tokens=300").run(context -> {
                        var component = context.getBean(BedrockClient.class);
                        assertEquals(new BedrockProperties(5100, 5200, 6000, 8000, 2, 300,
                                "amazon.nova-lite-v1:0", null),
                                context.getBean(BedrockProperties.class));
                        verifyNoInteractions(auth, builder);
                        BedrockRuntimeClient client = ReflectionTestUtils.invokeMethod(component, "getClient");
                        assertSame(client, ReflectionTestUtils.invokeMethod(component, "getClient"));
                        verify(auth).getProvider();
                        verify(builder).connectionTimeout(Duration.ofMillis(5100));
                        verify(builder).socketTimeout(Duration.ofMillis(5200));
                        verify(builder).buildWithDefaults(any());
                        var config = client.serviceClientConfiguration();
                        assertEquals(SETTINGS.region(), config.region());
                        var overrides = config.overrideConfiguration();
                        assertEquals(Duration.ofSeconds(6), overrides.apiCallAttemptTimeout().orElseThrow());
                        assertEquals(Duration.ofSeconds(8), overrides.apiCallTimeout().orElseThrow());
                        assertEquals(2, overrides.retryStrategy().orElseThrow().maxAttempts());
                        verify(http, never()).close();
                    });
            verify(http).close();
        }
    }

    /**
     * 未使用時・無効時・スタブ選択時は実通信の設定不備が他の Bean の起動に影響しない。
     *
     * @param mode
     *     実通信を許可しない設定
     */
    @ParameterizedTest
    @ValueSource(strings = { "", "enabled=false,stubflag=false", "enabled=true",
            "enabled=true,stubflag=true", "stubflag=false" })
    void skipsUnusedBedrockConfiguration(String mode) {
        var auth = mock(AwsAuthComponent.class);
        var context = bedrockContext(auth).withPropertyValues("aws.bedrock.max-attempts=invalid");
        if (!mode.isEmpty()) {
            for (String property : mode.split(",")) {
                context = context.withPropertyValues("aws.bedrock." + property);
            }
        }
        context.run(beans -> {
            assertTrue(beans.getBeansOfType(BedrockClient.class).isEmpty());
            assertTrue(beans.getBeansOfType(BedrockProperties.class).isEmpty());
            verifyNoInteractions(auth);
        });
    }

    /** 共通 YAML の既定値では再送せず、呼び出さないまま終了しても認証を要求しない。 */
    @Test
    void defaultsToOneAttemptWithoutInitializingClient() {
        var auth = mock(AwsAuthComponent.class);
        bedrockContext(auth).withInitializer(new ConfigDataApplicationContextInitializer())
                .withPropertyValues("spring.config.location=classpath:/common.yml",
                        "aws.bedrock.enabled=true", "aws.bedrock.stubflag=false")
                .run(context -> assertEquals(new BedrockProperties(3000, 25000, 30000, 35000, 1, 1000,
                        "amazon.nova-lite-v1:0", null),
                        context.getBean(BedrockProperties.class)));
        verifyNoInteractions(auth);
    }

    /** 通信設定が欠けている場合は Java 側で既定値を補わず、実通信を停止する。 */
    @Test
    void stopsWithoutConnectionSettings() {
        var auth = mock(AwsAuthComponent.class);
        bedrockContext(auth).withPropertyValues("aws.bedrock.enabled=true", "aws.bedrock.stubflag=false")
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    assertTrue(context.getBeansOfType(BedrockClient.class).isEmpty());
                    assertTrue(context.getBeansOfType(BedrockProperties.class).isEmpty());
                });
        verifyNoInteractions(auth);
    }

    /**
     * 指定のリージョンと認証情報を用いて、サービス固有のタイムアウトでクライアントを構築できることを確認する。
     *
     * @param factory
     *     検証対象クライアントの生成方法と期待する設定
     */
    @ParameterizedTest
    @MethodSource("clientFactories")
    void buildsClientWithServiceTimeouts(ClientFactory factory) {
        AwsAuthComponent auth = mock(AwsAuthComponent.class);
        when(auth.getProvider()).thenReturn(StaticCredentialsProvider.create(
                AwsBasicCredentials.create("test-access-key", "test-secret-key")));
        Object component = factory.createComponent().apply(auth);
        Apache5HttpClient.Builder httpBuilder = spy(Apache5HttpClient.builder());

        try (var httpClients = mockStatic(Apache5HttpClient.class, CALLS_REAL_METHODS)) {
            httpClients.when(Apache5HttpClient::builder).thenReturn(httpBuilder);
            try (AwsClient client = assertInstanceOf(factory.clientType(),
                    ReflectionTestUtils.invokeMethod(component, factory.methodName()))) {
                assertEquals(SETTINGS.region(),
                        client.serviceClientConfiguration().region());
                verify(auth).getProvider();
                verify(httpBuilder).connectionTimeout(
                        Duration.ofMillis(factory.connectionTimeout()));
                verify(httpBuilder)
                        .socketTimeout(Duration.ofMillis(factory.socketTimeout()));
                verify(httpBuilder).buildWithDefaults(any());
            }
        }
    }

    /**
     * クライアントの構築中に発生した例外を、原因を保持した接続エラーに変換することを確認する。
     *
     * @param factory
     *     検証対象クライアントの生成方法と期待する設定
     */
    @ParameterizedTest
    @MethodSource("clientFactories")
    void translatesClientConstructionFailure(ClientFactory factory) {
        AwsAuthComponent auth = mock(AwsAuthComponent.class);
        IllegalStateException failure = new IllegalStateException("認証情報の初期化に失敗");
        when(auth.getProvider()).thenThrow(failure);
        Object component = factory.createComponent().apply(auth);

        var invocationError = assertThrows(UndeclaredThrowableException.class,
                () -> ReflectionTestUtils.invokeMethod(component, factory.methodName()));
        var error = assertInstanceOf(SystemException.class, invocationError.getCause());
        assertEquals(CommonErrorCode.AWS_CLIENT_CONNECT_ERROR, error.getErrorCode());
        assertSame(failure, error.getCause());
    }

    /**
     * AWS 認証をモックに置き換え、JUnit と CI のない実行環境での登録条件を検査する。
     *
     * @param auth
     *     認証モック
     * @return Bedrock 実通信の登録条件を検証するコンテキスト
     */
    private ApplicationContextRunner bedrockContext(AwsAuthComponent auth) {
        return new ApplicationContextRunner().withBean(AwsProperties.class, () -> SETTINGS)
                .withBean(AwsAuthComponent.class, () -> auth)
                .withClassLoader(new FilteredClassLoader(Test.class))
                .withPropertyValues("spring.profiles.active=local", "CI=false", "CODEBUILD_BUILD_ID=",
                        "aws.region=ap-northeast-1", "aws.bedrock.model-id=amazon.nova-lite-v1:0")
                .withUserConfiguration(AwsBedrockComponent.class);
    }

    /**
     * 各サービスのクライアント生成処理と対応するタイムアウトを指定する。
     *
     * @return サービスごとのテストケース
     */
    private static Stream<ClientFactory> clientFactories() {
        return Stream.of(
                new ClientFactory(auth -> new AwsS3Component(SETTINGS, auth),
                        "getS3Client", S3Client.class, 1100, 1200),
                new ClientFactory(auth -> new AwsSesComponent(SETTINGS, auth, null,
                        new Configuration(Configuration.getVersion())),
                        "getSesClient", SesClient.class, 2100, 2200),
                new ClientFactory(
                        auth -> new AwsSqsComponent(JsonMapper.builder().build(),
                                SETTINGS, auth),
                        "getSqsClient", SqsClient.class, 3100, 3200),
                new ClientFactory(auth -> new AwsSystemsManagerComponent(SETTINGS, auth,
                        new SystemProperties("20", Environment.DEV)),
                        "getSsmClient", SsmClient.class, 4100, 4200));
    }

    /**
     * AWSクライアントを生成するテストケースの入力と期待値を保持する。
     *
     * @param createComponent
     *     テスト用の認証処理からコンポーネントを組み立てる関数
     * @param methodName
     *     クライアントを生成するメソッド名
     * @param clientType
     *     期待するAWSサービスクライアントの型
     * @param connectionTimeout
     *     期待する接続タイムアウト（ミリ秒）
     * @param socketTimeout
     *     期待するソケットタイムアウト（ミリ秒）
     * @version 1.0.0
     */
    public record ClientFactory(Function<AwsAuthComponent, Object> createComponent,
            String methodName, Class<? extends AwsClient> clientType,
            int connectionTimeout, int socketTimeout) {
    }
}
