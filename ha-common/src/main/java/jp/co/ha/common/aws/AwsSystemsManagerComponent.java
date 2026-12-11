package jp.co.ha.common.aws;

import static jp.co.ha.common.exception.CommonErrorCode.*;

import java.time.Duration;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.stereotype.Component;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.system.SystemProperties;
import jp.co.ha.common.util.StringUtil;
import software.amazon.awssdk.http.apache5.Apache5HttpClient;
import software.amazon.awssdk.services.ssm.SsmClient;
import software.amazon.awssdk.services.ssm.model.GetParameterRequest;
import software.amazon.awssdk.services.ssm.model.GetParameterResponse;

/**
 * Parameter Storeの値と、ローカル環境の暗号設定を取得するコンポーネント。
 * 
 * @version 1.0.0
 */
@Component
public class AwsSystemsManagerComponent {

    /** キー：Slack Token */
    public static final String KEY_SLACK_TOKEN = "slack_token";
    /** キー：システムメールアドレス */
    public static final String KEY_SYSTEM_MAILADDRESS = "system_mailaddress";
    /** キー：暗号化モード */
    public static final String KEY_CRYPT_MODE = "crypt_mode";
    /** キー：暗号化キー */
    public static final String KEY_CRYPT_KEY = "crypt_key";
    /** キー：シフト数 */
    public static final String KEY_CRYPT_SHIFT = "crypt_shift";
    /** パラメータを取得するときのキーと復号指定を記録するロガー。 */
    private static final Logger LOG = LoggerFactory
            .getLogger(AwsSystemsManagerComponent.class);

    /** AWS設定ファイル情報 */
    private final AwsProperties awsProps;
    /** AWS認証情報Component */
    private final AwsAuthComponent auth;
    /** システム設定ファイル情報 */
    private final SystemProperties systemProps;
    /** 起動時に読み込んだローカルの暗号設定。 */
    private final Map<String, String> localCryptSettings;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param awsProps
     *     AWS設定ファイル情報
     * @param auth
     *     AWS認証情報Component
     * @param systemProps
     *     システム設定ファイル情報
     * @param springEnvironment
     *     ローカルの暗号設定を解決する環境情報
     */
    @Autowired
    public AwsSystemsManagerComponent(AwsProperties awsProps, AwsAuthComponent auth,
            SystemProperties systemProps, ConfigurableEnvironment springEnvironment) {
        this(awsProps, auth, systemProps, systemProps.environment() == SystemProperties.Environment.LOCAL
                ? Map.of(KEY_CRYPT_MODE, getLocalCryptValue(springEnvironment, "crypt.mode"),
                        KEY_CRYPT_KEY, getLocalCryptValue(springEnvironment, "crypt.key"),
                        KEY_CRYPT_SHIFT, getLocalCryptValue(springEnvironment, "crypt.shift"))
                : Map.of());
    }

    /**
     * AWS連携の依存先と読み込み済みの暗号設定を設定する。
     *
     * @param awsProps
     *     AWS接続設定
     * @param auth
     *     AWS認証情報コンポーネント
     * @param systemProps
     *     システム設定
     * @param localCryptSettings
     *     起動時に解決したローカルの暗号設定
     */
    private AwsSystemsManagerComponent(AwsProperties awsProps, AwsAuthComponent auth,
            SystemProperties systemProps, Map<String, String> localCryptSettings) {
        this.awsProps = awsProps;
        this.auth = auth;
        this.systemProps = systemProps;
        this.localCryptSettings = Map.copyOf(localCryptSettings);
    }

    /**
     * ローカルの暗号設定またはParameter Storeの値を取得する。
     *
     * @param key
     *     キー
     * @return 値
     * @throws BaseException
     *     対象の設定値を取得できない場合
     */
    public String getValue(String key) throws BaseException {
        return this.getValue(key, false);
    }

    /**
     * ローカルの暗号設定またはParameter Storeの値を取得する。
     *
     * @param key
     *     キー
     * @param decrypt
     *     キーが暗号化項目(secure string)の場合、trueを指定
     * @return 値
     * @throws BaseException
     *     対象の設定値を取得できない場合
     */
    public String getValue(String key, boolean decrypt) throws BaseException {

        String localValue = key == null ? null : localCryptSettings.get(key);
        if (localValue != null) {
            if (localValue.isBlank()) {
                throw new SystemException(new IllegalStateException("ローカルの暗号設定が未指定です " + key));
            }
            return localValue;
        }
        String envKey = StringUtil.THRASH
                + systemProps.environment().getValue()
                + StringUtil.THRASH + key;
        LOG.debug("key=%s, decrypt=%s".formatted(envKey, decrypt));

        GetParameterResponse res = getSsmClient()
                .getParameter(GetParameterRequest.builder()
                        .name(envKey)
                        .withDecryption(decrypt)
                        .build());
        return res.parameter().value();
    }

    /**
     * 環境変数の暗号設定を文字どおりに取得する。環境変数がない場合はSpringの設定を参照する。
     *
     * @param springEnvironment
     *     ローカルの暗号設定を解決する環境情報
     * @param property
     *     ローカル暗号設定のプロパティ名
     * @return 暗号設定の値
     */
    private static String getLocalCryptValue(ConfigurableEnvironment springEnvironment, String property) {
        var environmentVariables = springEnvironment.getPropertySources()
                .get(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
        // 暗号鍵にプレースホルダーと同じ文字列が含まれていても、置換せずに使用する。
        if (environmentVariables != null && environmentVariables.getProperty(property) instanceof String value) {
            return value;
        }
        return springEnvironment.getProperty(property, "");
    }

    /**
     * Systems Manager用の接続・ソケットタイムアウトを設定したクライアントを生成する
     *
     * @return 接続とソケットのタイムアウトを設定したSystems Managerクライアント
     * @throws BaseException
     *     AWSクライアント接続エラー
     */
    private SsmClient getSsmClient() throws BaseException {

        try {
            Apache5HttpClient.Builder httpClientBuilder = Apache5HttpClient.builder()
                    .connectionTimeout(
                            Duration.ofMillis(awsProps.ssmConnnectionTimeout()))
                    .socketTimeout(Duration.ofMillis(awsProps.ssmSocketTimeout()));

            return SsmClient.builder()
                    .region(awsProps.region())
                    .credentialsProvider(auth.getProvider())
                    .httpClientBuilder(httpClientBuilder)
                    .build();

        } catch (Exception e) {
            throw new SystemException(AWS_CLIENT_CONNECT_ERROR, e);
        }
    }
}
