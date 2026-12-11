package jp.co.ha.common.aws;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.UndeclaredThrowableException;
import java.time.Duration;
import java.util.function.Function;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;

import freemarker.template.Configuration;
import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.system.SystemProperties;
import jp.co.ha.common.system.SystemProperties.Environment;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.awscore.AwsClient;
import software.amazon.awssdk.http.apache5.Apache5HttpClient;
import software.amazon.awssdk.regions.Region;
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
    private static final AwsProperties SETTINGS = new AwsProperties(Region.AP_NORTHEAST_1, "unit-bucket",
            1100, 1200, 2100, 2200, false, "unit.fifo", 3100, 3200, 4100, 4200);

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
                assertEquals(SETTINGS.region(), client.serviceClientConfiguration().region());
                verify(auth).getProvider();
                verify(httpBuilder).connectionTimeout(Duration.ofMillis(factory.connectionTimeout()));
                verify(httpBuilder).socketTimeout(Duration.ofMillis(factory.socketTimeout()));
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
                new ClientFactory(auth -> new AwsSqsComponent(JsonMapper.builder().build(), SETTINGS, auth),
                        "getSqsClient", SqsClient.class, 3100, 3200),
                new ClientFactory(auth -> new AwsSystemsManagerComponent(SETTINGS, auth,
                        new SystemProperties("20", Environment.DEV), new MockEnvironment()),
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
