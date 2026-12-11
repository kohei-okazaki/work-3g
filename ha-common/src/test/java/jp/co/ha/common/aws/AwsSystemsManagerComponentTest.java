package jp.co.ha.common.aws;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.mock.env.MockEnvironment;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.system.SystemProperties;
import jp.co.ha.common.system.SystemProperties.Environment;
import software.amazon.awssdk.regions.Region;

/**
 * 暗号設定を実行環境に応じた取得元から読み込むことを検証する。
 *
 * @version 1.0.0
 */
public class AwsSystemsManagerComponentTest {

    /**
     * localの暗号設定を環境から取得し、AWS認証情報を参照しないことを確認する。
     *
     * @param key
     *     暗号設定の識別子
     * @param variable
     *     環境変数に相当する設定キー
     * @param value
     *     テスト用の設定値
     */
    @ParameterizedTest
    @CsvSource({ "crypt_mode,CRYPT_MODE,AES", "crypt_key,CRYPT_KEY,fixture-test-key",
            "crypt_shift,CRYPT_SHIFT,3" })
    void readsLocalCryptSettings(String key, String variable, String value) {
        var auth = mock(AwsAuthComponent.class);
        localContext(auth).withPropertyValues(variable + "=" + value)
                .run(context -> {
                    assertThat(context.getBean(AwsSystemsManagerComponent.class).getValue(key)).isEqualTo(value);
                    verifyNoInteractions(auth);
                });
    }

    /**
     * 環境変数に含まれるプレースホルダー形式の文字列を暗号鍵の一部として扱う。
     *
     * @throws BaseException
     *     暗号鍵を取得できない場合
     */
    @Test
    void preservesLiteralKeyFromEnvironment() throws BaseException {
        var auth = mock(AwsAuthComponent.class);
        var properties = new MockEnvironment();
        var sourceName = StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME;
        var literalKey = "fixture-${UNDEFINED_SETTING}";
        properties.getPropertySources().addFirst(
                new SystemEnvironmentPropertySource(sourceName, Map.of("CRYPT_KEY", literalKey)));
        var component = new AwsSystemsManagerComponent(mock(AwsProperties.class), auth,
                new SystemProperties("10", Environment.LOCAL), properties);
        assertThat(component.getValue(AwsSystemsManagerComponent.KEY_CRYPT_KEY)).isEqualTo(literalKey);
        verifyNoInteractions(auth);
    }

    /**
     * localで暗号設定が空の場合にParameter Storeへ接続せずエラーにする。
     *
     * @param key
     *     暗号設定の識別子
     * @param variable
     *     空にする設定キー
     */
    @ParameterizedTest
    @CsvSource({ "crypt_mode,crypt.mode", "crypt_key,crypt.key", "crypt_shift,crypt.shift" })
    void rejectsEmptyLocalCryptSettings(String key, String variable) {
        var auth = mock(AwsAuthComponent.class);
        localContext(auth).withPropertyValues(variable + "=")
                .run(context -> {
                    var component = context.getBean(AwsSystemsManagerComponent.class);
                    assertThatThrownBy(() -> component.getValue(key)).isInstanceOf(SystemException.class);
                    verifyNoInteractions(auth);
                });
    }

    /**
     * devの暗号設定とlocalの他の設定がParameter Storeの取得経路を利用することを確認する。
     *
     * @param environment
     *     アプリケーションの実行環境
     * @param key
     *     取得対象の識別子
     * @throws Exception
     *     AWS認証情報モックの設定に失敗した場合
     */
    @ParameterizedTest
    @CsvSource({ "DEV,crypt_key", "LOCAL,slack_token" })
    void keepsParameterStoreForOtherSettings(Environment environment, String key) throws Exception {
        var auth = mock(AwsAuthComponent.class);
        var aws = mock(AwsProperties.class);
        when(aws.region()).thenReturn(Region.AP_NORTHEAST_1);
        var unavailable = new IllegalStateException("AWS接続をテスト内で停止");
        when(auth.getProvider()).thenThrow(unavailable);
        var properties = new MockEnvironment().withProperty("crypt.key", "fixture");
        var component = new AwsSystemsManagerComponent(aws, auth,
                new SystemProperties("10", environment), properties);
        assertThatThrownBy(() -> component.getValue(key))
                .isInstanceOf(SystemException.class)
                .hasCause(unavailable);
    }

    /**
     * 実際のlocal用YAMLとテスト用のAWS依存関係でコンテキストを組み立てる。
     *
     * @param auth
     *     呼び出し有無を検証するAWS認証情報コンポーネント
     * @return ローカル設定読み込み用のコンテキストランナー
     */
    private ApplicationContextRunner localContext(AwsAuthComponent auth) {
        return new ApplicationContextRunner()
                .withInitializer(context -> context.getEnvironment().getPropertySources()
                        .remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME))
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withPropertyValues("spring.config.import=classpath:/common.yml", "spring.profiles.active=local")
                .withBean(AwsProperties.class, () -> mock(AwsProperties.class))
                .withBean(AwsAuthComponent.class, () -> auth)
                .withBean(SystemProperties.class, () -> new SystemProperties("10", Environment.LOCAL))
                .withUserConfiguration(AwsSystemsManagerComponent.class);
    }
}
