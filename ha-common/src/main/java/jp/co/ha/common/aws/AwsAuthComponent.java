package jp.co.ha.common.aws;

import static jp.co.ha.common.exception.CommonErrorCode.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import jp.co.ha.common.exception.SystemRuntimeException;
import jp.co.ha.common.system.SystemProperties;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.ProfileCredentialsProvider;

/**
 * AWS認証情報のComponent<br>
 * ※ローカルPCの場合、事前にCLI用のIAMユーザを設定しておくこと
 *
 * @version 1.0.0
 */
@Component
public class AwsAuthComponent {

    /** システム設定ファイル情報 */
    @Autowired
    private SystemProperties systemProps;

    /**
     * システム設定ファイル情報.環境より、以下の{@linkplain AwsCredentialsProvider}インスタンスを返す<br>
     * <ul>
     * <li>ローカル環境の場合、{@linkplain ProfileCredentialsProvider}</li>
     * <li>dev環境の場合、{@linkplain DefaultCredentialsProvider}</li>
     * </ul>
     *
     * @return 現在の実行環境に応じたAWS認証情報プロバイダー
     * @throws SystemRuntimeException
     *     認証方式が定義されていない実行環境が指定された場合
     */
    public AwsCredentialsProvider getProvider() {
        switch (systemProps.environment()) {
        case LOCAL:
            return ProfileCredentialsProvider.create();
        case DEV:
            return DefaultCredentialsProvider.builder().build();
        default:
            // システムプロパティの環境がNullや実行可能環境でない場合
            throw new SystemRuntimeException(UNEXPECTED_ERROR,
                    "環境情報の設定が不正です。env=" + systemProps.environment());
        }
    }

}
