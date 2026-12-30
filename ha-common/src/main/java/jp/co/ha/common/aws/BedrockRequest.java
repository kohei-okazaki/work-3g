package jp.co.ha.common.aws;

import jp.co.ha.common.log.annotation.Ignore;

/**
 * テキストによる単発の推論要求。本文は共通ログと文字列表現の両方から除外する。
 *
 * @param modelId
 *     呼び出し元が選択したモデル ID または推論プロファイル ID
 * @param systemPrompt
 *     モデルへの指示
 * @param userMessage
 *     ユーザーの発言
 * @param maxTokens
 *     今回の最大出力トークン数
 * @param temperature
 *     生成時の温度。未指定または非対応なら null
 * @version 1.0.0
 */
public record BedrockRequest(@Ignore String modelId, @Ignore String systemPrompt,
        @Ignore String userMessage, @Ignore int maxTokens, @Ignore Float temperature) {

    @Override
    public String toString() {
        return "BedrockRequest[redacted]";
    }
}
