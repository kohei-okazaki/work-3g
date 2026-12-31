package jp.co.ha.common.aws;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.Name;

/**
 * 実通信専用の推論先と制限値。既存の AWS サービスの必須設定から分離する。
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
 * @param modelId
 *     東京のモデル ID または日本国内の推論プロファイル ID
 * @param temperature
 *     生成時の温度。未指定なら送信しない
 * @version 1.0.0
 */
@ConfigurationProperties("aws.bedrock")
public record BedrockProperties(
        @Name("connection.timeout") int connectionTimeout,
        @Name("socket.timeout") int socketTimeout,
        int apiCallAttemptTimeout,
        int apiCallTimeout,
        int maxAttempts,
        int maxTokens,
        String modelId, Float temperature) {

    /**
     * 設定済みの推論先と推論条件で単発の要求を作る。
     *
     * @param systemPrompt
     *     モデルへの指示
     * @param userMessage
     *     送信を許可された本文
     * @return 実通信設定を反映した要求
     */
    public BedrockRequest request(String systemPrompt, String userMessage) {
        return new BedrockRequest(modelId, systemPrompt, userMessage, maxTokens, temperature);
    }

    /**
     * 国内の推論先、モデル別の出力上限、温度、試行時間と回数を確認する。
     *
     * @return 送信に使用できる設定なら true
     */
    public boolean isValid() {
        int tokenLimit = switch (modelId) {
        case "amazon.nova-lite-v1:0" -> 10000;
        case "jp.amazon.nova-2-lite-v1:0" -> 64000;
        case null, default -> 0;
        };
        return maxTokens > 0 && maxTokens <= tokenLimit
                && (temperature == null || temperature >= 0 && temperature <= 1)
                && connectionTimeout > 0 && socketTimeout > 0
                && Math.max(connectionTimeout, socketTimeout) <= apiCallAttemptTimeout
                && apiCallAttemptTimeout <= apiCallTimeout
                && maxAttempts >= 1 && maxAttempts <= 3;
    }
}
