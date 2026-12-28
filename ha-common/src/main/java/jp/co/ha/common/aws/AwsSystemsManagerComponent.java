package jp.co.ha.common.aws;

import static jp.co.ha.common.exception.CommonErrorCode.AWS_CLIENT_CONNECT_ERROR;

import java.time.Duration;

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
 * AWS-Systems ManagerのComponent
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
    private static final Logger logger = LoggerFactory
            .getLogger(AwsSystemsManagerComponent.class);

    /** AWS設定ファイル情報 */
    private final AwsProperties awsProps;
    /** AWS認証情報Component */
    private final AwsAuthComponent awsAuthComponent;
    /** システム設定ファイル情報 */
    private final SystemProperties systemProps;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param awsProps
     *     AWS設定ファイル情報
     * @param awsAuthComponent
     *     AWS認証情報Component
     * @param systemProps
     *     システム設定ファイル情報
     */
    public AwsSystemsManagerComponent(AwsProperties awsProps, AwsAuthComponent awsAuthComponent,
            SystemProperties systemProps) {
        this.awsProps = awsProps;
        this.awsAuthComponent = awsAuthComponent;
        this.systemProps = systemProps;
    }

    /**
     * Parameter Storeから値を取得し、暗号設定がSecureStringの場合は復号する。
     *
     * @param key
     *     キー
     * @return 値
     * @throws BaseException
     *     Systems Managerから値の取得に失敗した場合
     */
    public String getValue(String key) throws BaseException {
        boolean decrypt = KEY_CRYPT_MODE.equals(key) || KEY_CRYPT_KEY.equals(key)
                || KEY_CRYPT_SHIFT.equals(key);
        return this.getValue(key, decrypt);
    }

    /**
     * Systems Managerに登録されている値を取得
     *
     * @param key
     *     キー
     * @param decrypt
     *     キーが暗号化項目(secure string)の場合、trueを指定
     * @return 値
     * @throws BaseException
     *     Systems Managerから値の取得に失敗した場合
     */
    public String getValue(String key, boolean decrypt) throws BaseException {

        String envKey = StringUtil.THRASH
                + systemProps.environment().getValue()
                + StringUtil.THRASH + key;
        logger.debug("key=%s, decrypt=%s".formatted(envKey, decrypt));

        GetParameterResponse res = getSsmClient()
                .getParameter(GetParameterRequest.builder()
                        .name(envKey)
                        .withDecryption(decrypt)
                        .build());
        return res.parameter().value();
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
                    .credentialsProvider(awsAuthComponent.getProvider())
                    .httpClientBuilder(httpClientBuilder)
                    .build();

        } catch (Exception e) {
            throw new SystemException(AWS_CLIENT_CONNECT_ERROR, e);
        }
    }
}
