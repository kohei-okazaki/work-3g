package jp.co.ha.common.aws.impl;

import java.util.List;

import jp.co.ha.common.aws.BedrockClient;
import jp.co.ha.common.aws.BedrockRequest;
import jp.co.ha.common.aws.BedrockResponse;

/**
 * AI健康分析の開発用に、送信内容に依存しない回答例を通信・課金なしで返す。
 *
 * @version 1.0.0
 */
public class StubBedrockClient implements BedrockClient {

    /** 実際の記録から得た結果と混同しないように回答例と明示する。 */
    private static final String SAMPLE = """
            {
              "summary": "記録を振り返るためのスタブ回答例です。",
              "bodyAnalysis": "体重と体組成を同じ条件で測った日の記録を見比べましょう。",
              "goalAnalysis": "目標と記録を並べて振り返りましょう。",
              "exerciseAnalysis": "運動した日と休んだ日の記録を確認しましょう。",
              "nutritionAnalysis": "食事の記録から普段の食事の傾向を振り返りましょう。",
              "recommendations": ["無理のない範囲で記録を続けましょう。"],
              "precautions": ["短期間の変化だけで判断しないようにしましょう。"],
              "insufficientData": []
            }""";

    @Override
    public BedrockResponse converse(BedrockRequest request) {
        return new BedrockResponse(List.of(new BedrockResponse.Block("TEXT", SAMPLE)),
                "end_turn", 0, 0, 0, null, true);
    }
}
