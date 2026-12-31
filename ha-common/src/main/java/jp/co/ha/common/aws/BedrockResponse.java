package jp.co.ha.common.aws;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import jp.co.ha.common.log.annotation.Ignore;

/**
 * 推論結果。本文が空でも使用量を保持し、報告されなかった数値は null のまま返す。
 *
 * @param blocks
 *     受信順のブロック。出力がない場合は空リスト
 * @param stopReason
 *     停止理由の原値。未取得時は null
 * @param inputTokens
 *     入力トークン数
 * @param outputTokens
 *     出力トークン数
 * @param totalTokens
 *     報告された合計トークン数
 * @param requestId
 *     AWS リクエスト ID。未取得時は null
 * @param stub
 *     スタブの応答なら true
 * @version 1.0.0
 */
public record BedrockResponse(@Ignore List<Block> blocks, @Ignore String stopReason,
        @Ignore Integer inputTokens, @Ignore Integer outputTokens, @Ignore Integer totalTokens,
        @Ignore String requestId, @Ignore boolean stub) {

    /** 検証前後でブロックの内容や順番が変わらないようにする。 */
    public BedrockResponse {
        blocks = List.copyOf(blocks);
    }

    /**
     * テキスト部分を受信順に連結する。ブロック数や種類の検証には blocks を使う。
     *
     * @return 連結した本文。テキストがなければ空文字列
     */
    public String text() {
        return blocks.stream().map(Block::text).filter(Objects::nonNull)
                .collect(Collectors.joining());
    }

    /**
     * 未検証の出力を除き、停止理由と費用の照合に必要な値だけを残す。
     *
     * @return 本文なしの応答
     */
    public BedrockResponse withoutContent() {
        return new BedrockResponse(List.of(), stopReason, inputTokens, outputTokens, totalTokens, requestId, stub);
    }

    /**
     * 合計が省略された応答でも、入出力がともに判明していれば精算できる。
     *
     * @return 使用量が有効ならtrue
     */
    public boolean hasValidUsage() {
        return inputTokens != null && outputTokens != null && inputTokens >= 0 && outputTokens >= 0
                && (totalTokens == null || (long) inputTokens + outputTokens == totalTokens);
    }

    @Override
    public String toString() {
        return "BedrockResponse[redacted]";
    }

    /**
     * 非テキスト出力は種類だけを残し、ツール入力や推論の内部情報を引き渡さない。
     *
     * @param type
     *     ブロックの種類
     * @param text
     *     テキスト本文。非テキストなら null
     * @version 1.0.0
     */
    public record Block(@Ignore String type, @Ignore String text) {

        @Override
        public String toString() {
            return "Block[redacted]";
        }
    }
}
