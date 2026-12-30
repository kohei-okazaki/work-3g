package jp.co.ha.db.condition;

import java.math.BigDecimal;

/**
 * 送信が確定した試行の精算内容を保持する。未取得のトークン数はnullとする。
 *
 * @param settledUsd
 *     精算額（USD）
 * @param inputTokens
 *     入力トークン数
 * @param outputTokens
 *     出力トークン数
 * @param totalTokens
 *     合計トークン数
 * @param outcome
 *     実行結果区分
 * @param requestId
 *     照合用要求ID
 * @version 1.0.0
 */
public record AiHealthSettlement(BigDecimal settledUsd, Integer inputTokens, Integer outputTokens,
        Integer totalTokens, String outcome, String requestId) {

    @Override
    public String toString() {
        return "AiHealthSettlement";
    }
}
