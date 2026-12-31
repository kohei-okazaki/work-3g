package jp.co.ha.business.aihealth.dto;

import jp.co.ha.common.aws.BedrockResponse;
import jp.co.ha.common.log.annotation.Ignore;

/**
 * 実行管理が回答の採否と精算を独立に扱うための生成結果。
 *
 * @param advice
 *     検証済みの回答。失敗時はnull
 * @param error
 *     失敗区分。成功時はnull
 * @param usage
 *     精算に渡す本文を除いた通信結果。応答がなければnull
 * @version 1.0.0
 */
public record AiHealthGenerationResult(@Ignore AiHealthAdvice advice, Error error, @Ignore BedrockResponse usage) {

    /** 未検証本文を精算や保存へ渡さない。 */
    public AiHealthGenerationResult {
        if (usage != null) {
            usage = usage.withoutContent();
        }
    }

    /**
     * 生成の失敗区分。例外詳細や不正回答を含めない。
     *
     * @version 1.0.0
     */
    public enum Error {
        /** 分析に必要な記録がない */
        INSUFFICIENT_DATA,
        /** 入力の上界が設定を超えた */
        INPUT_LIMIT_EXCEEDED,
        /** モデルと指示の組合せで入力上界を保証できない */
        INPUT_BOUND_UNKNOWN,
        /** 送信許可なし、使用済みまたは別モード */
        NOT_AUTHORIZED,
        /** 停止中、設定・権限不備 */
        MODEL_UNAVAILABLE,
        /** 通信時の明示的な拒否 */
        COMMUNICATION_FAILED,
        /** 応答が通常終了しなかった */
        INCOMPLETE,
        /** 構造、型、長さ、件数の違反 */
        INVALID_FORMAT,
        /** 記録との矛盾、未許可の内容 */
        INVALID_CONTENT,
        /** 通信結果または使用量が不明 */
        RESULT_UNKNOWN
    }
}
