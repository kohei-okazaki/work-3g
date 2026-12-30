package jp.co.ha.common.aws;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.boot.context.properties.bind.Name;

/**
 * 実通信専用の制限値。既存の AWS サービスの必須設定から分離する。
 *
 * @param connectionTimeout
 *     接続タイムアウト（ミリ秒）
 * @param socketTimeout
 *     ソケットタイムアウト（ミリ秒）
 * @param apiCallAttemptTimeout
 *     1試行のタイムアウト（ミリ秒）
 * @param apiCallTimeout
 *     バックオフを含む全試行のタイムアウト（ミリ秒）
 * @param maxAttempts
 *     初回を含む最大試行回数
 * @param maxTokens
 *     1要求で許可する出力トークン数の上限
 * @version 1.0.0
 */
@ConfigurationProperties("aws.bedrock")
public record BedrockProperties(
        @Name("connection.timeout") @DefaultValue("3000") int connectionTimeout,
        @Name("socket.timeout") @DefaultValue("25000") int socketTimeout,
        @DefaultValue("30000") int apiCallAttemptTimeout,
        @DefaultValue("35000") int apiCallTimeout,
        @DefaultValue("1") int maxAttempts,
        @DefaultValue("1000") int maxTokens) {

    /**
     * 個々の通信が試行時間内に収まり、総試行回数と出力上限が有効か確認する。
     *
     * @return 送信に使用できる設定なら true
     */
    boolean isValid() {
        return connectionTimeout > 0 && socketTimeout > 0
                && Math.max(connectionTimeout, socketTimeout) <= apiCallAttemptTimeout
                && apiCallAttemptTimeout <= apiCallTimeout
                && maxAttempts >= 1 && maxAttempts <= 3 && maxTokens > 0;
    }
}
