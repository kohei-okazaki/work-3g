package jp.co.ha.common.aws;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.StandardEnvironment;

import jp.co.ha.common.aws.impl.StubBedrockClient;
import jp.co.ha.common.config.BedrockConfig;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;

/**
 * 開発端末の設定から切り離し、アプリが取り込む共通 YAML の既定値と切り替えを確認する。
 *
 * @version 1.0.0
 */
public class BedrockConfigurationTest {

    /** 実通信しない経路で認証を要求していないか検査する。 */
    private final AwsAuthComponent awsAuthComponent = mock(AwsAuthComponent.class);

    /** local の既定設定では実通信を開始しない。 */
    @Test
    void defaultsToStubLocally() {
        runtime("local").run(beans -> {
            var env = beans.getEnvironment();
            assertEquals("true", env.getProperty("aws.bedrock.enabled"));
            assertEquals("true", env.getProperty("aws.bedrock.stubflag"));
            assertEquals("amazon.nova-lite-v1:0", env.getProperty("aws.bedrock.model-id"));
            assertInstanceOf(StubBedrockClient.class, beans.getBean(BedrockClient.class));
            assertTrue(beans.getBeansOfType(BedrockProperties.class).isEmpty());
            verifyNoInteractions(awsAuthComponent);
        });
    }

    /** dev は有効化と推論先の指定を待つ。 */
    @Test
    void disablesGenerationByDefaultInDev() {
        runtime("dev").run(beans -> {
            var env = beans.getEnvironment();
            assertEquals("false", env.getProperty("aws.bedrock.enabled"));
            assertEquals("false", env.getProperty("aws.bedrock.stubflag"));
            assertEquals("", env.getProperty("aws.bedrock.model-id"));
            assertTrue(beans.getBeansOfType(BedrockClient.class).isEmpty());
            verifyNoInteractions(awsAuthComponent);
        });
    }

    /** local でスタブを解除したときにだけ実通信用の既定値を読み込む。 */
    @Test
    void selectsLocalModelWithoutCreatingSdkClient() {
        runtime("local").withPropertyValues("aws.bedrock.stubflag=false").run(beans -> {
            assertInstanceOf(AwsBedrockComponent.class, beans.getBean(BedrockClient.class));
            var settings = beans.getBean(BedrockProperties.class);
            assertEquals(new BedrockProperties(3000, 25000, 30000, 35000, 1, 1000,
                    "amazon.nova-lite-v1:0", null), settings);
            verifyNoInteractions(awsAuthComponent);
        });
    }

    /** dev で上書きした各プロパティを推論要求まで反映する。 */
    @Test
    void bindsRealSettingsAndCreatesRequest() {
        runtime("dev").withPropertyValues("aws.bedrock.enabled=true",
                "aws.bedrock.model-id=jp.amazon.nova-2-lite-v1:0", "aws.bedrock.temperature=0.2",
                "aws.bedrock.connection.timeout=1100", "aws.bedrock.socket.timeout=2200",
                "aws.bedrock.api-call-attempt-timeout=3300", "aws.bedrock.api-call-timeout=4400",
                "aws.bedrock.max-attempts=2", "aws.bedrock.max-tokens=512").run(beans -> {
                    assertInstanceOf(AwsBedrockComponent.class, beans.getBean(BedrockClient.class));
                    var settings = beans.getBean(BedrockProperties.class);
                    assertEquals(new BedrockProperties(1100, 2200, 3300, 4400, 2, 512,
                            "jp.amazon.nova-2-lite-v1:0", 0.2f), settings);
                    assertEquals(new BedrockRequest("jp.amazon.nova-2-lite-v1:0", "s", "u", 512, 0.2f),
                            settings.request("s", "u"));
                    verifyNoInteractions(awsAuthComponent);
                });
    }

    /**
     * スタブと停止時は実通信設定が壊れていても SDK を生成せず、認証を開始しない。
     *
     * @param profile
     *     実行環境
     */
    @ParameterizedTest
    @ValueSource(strings = { "local", "dev" })
    void keepsStubAndDisabledModesOffline(String profile) {
        try (var sdk = mockStatic(BedrockRuntimeClient.class)) {
            var runner = runtime(profile).withPropertyValues("aws.bedrock.max-attempts=invalid");
            runner.withPropertyValues("aws.bedrock.enabled=true", "aws.bedrock.stubflag=true")
                    .run(beans -> {
                        var client = beans.getBean(BedrockClient.class);
                        assertTrue(client.converse(new BedrockRequest("stub", "s", "u", 1, null)).stub());
                        assertTrue(beans.getBeansOfType(BedrockProperties.class).isEmpty());
                    });
            for (String flag : new String[] { "true", "false" }) {
                assertStopped(runner.withPropertyValues("aws.bedrock.enabled=false",
                        "aws.bedrock.stubflag=" + flag));
            }
            sdk.verifyNoInteractions();
        }
    }

    /** 有効化してもモデル未指定の dev と JUnit では実通信用 Bean を作らない。 */
    @Test
    void rejectsMissingDevModelAndRealModeUnderJUnit() {
        assertStopped(runtime("dev").withPropertyValues("aws.bedrock.enabled=true"));
        assertStopped(context("local").withPropertyValues("aws.bedrock.stubflag=false"));
    }

    /**
     * 実通信を禁止する実行環境や不正な設定値でもアプリ自体は起動できる。
     *
     * @param property
     *     実通信を禁止する条件
     */
    @ParameterizedTest
    @ValueSource(strings = { "CI=true", "CODEBUILD_BUILD_ID=build", "spring.profiles.active=local,ci",
            "spring.profiles.active=local,test", "aws.region=us-east-1", "aws.bedrock.model-id=",
            "aws.bedrock.model-id=apac.amazon.nova-lite-v1:0",
            "aws.bedrock.model-id=global.amazon.nova-2-lite-v1:0",
            "aws.bedrock.connection.timeout=0", "aws.bedrock.socket.timeout=30001",
            "aws.bedrock.api-call-timeout=29999", "aws.bedrock.max-attempts=invalid",
            "aws.bedrock.max-attempts=4", "aws.bedrock.max-tokens=10001",
            "aws.bedrock.temperature=NaN", "aws.bedrock.temperature=-0.1",
            "aws.bedrock.temperature=1.1", "aws.bedrock.temperature=invalid" })
    void rejectsUnsafeRealMode(String property) {
        assertStopped(runtime("local").withPropertyValues("aws.bedrock.stubflag=false", property));
    }

    /**
     * 通信以外の設定を利用でき、実通信もスタブも登録されないことを確認する。
     *
     * @param runner
     *     生成を停止する設定
     */
    private void assertStopped(ApplicationContextRunner runner) {
        runner.run(beans -> {
            assertNull(beans.getStartupFailure());
            assertTrue(beans.getBeansOfType(BedrockClient.class).isEmpty());
            assertTrue(beans.getBeansOfType(BedrockProperties.class).isEmpty());
            verifyNoInteractions(awsAuthComponent);
        });
    }

    /**
     * SDK や認証を使わず、JUnit を含まない実行時クラスパスを再現する。
     *
     * @param profile
     *     読み込む Spring プロファイル
     * @return 配布時の登録条件を検証するコンテキスト
     */
    private ApplicationContextRunner runtime(String profile) {
        return context(profile).withClassLoader(new FilteredClassLoader(Test.class));
    }

    /**
     * 実際のプロファイル別ファイルを読み、認証の取得元をモックにする。
     *
     * @param profile
     *     読み込む Spring プロファイル
     * @return 共通設定の試験用コンテキスト
     */
    private ApplicationContextRunner context(String profile) {
        return new ApplicationContextRunner().withInitializer(context -> {
            var sources = context.getEnvironment().getPropertySources();
            sources.remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
            sources.remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);
            new ConfigDataApplicationContextInitializer().initialize(context);
        }).withPropertyValues("spring.config.location=classpath:/common.yml",
                "spring.profiles.active=" + profile)
                .withUserConfiguration(AwsSettings.class, BedrockConfig.class)
                .withBean(AwsAuthComponent.class, () -> awsAuthComponent);
    }

    /**
     * 他の AWS サービスを起動せずに共通設定のバインドと検証を有効にする。
     *
     * @version 1.0.0
     */
    @EnableConfigurationProperties(AwsProperties.class)
    public static class AwsSettings {
    }
}
