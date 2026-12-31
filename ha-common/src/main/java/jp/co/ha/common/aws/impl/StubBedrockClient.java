package jp.co.ha.common.aws.impl;

import java.util.List;

import jp.co.ha.common.aws.BedrockClient;
import jp.co.ha.common.aws.BedrockRequest;
import jp.co.ha.common.aws.BedrockResponse;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * AI健康分析の開発用に、通信・課金なしで記録の有無に対応する回答例を返す。
 *
 * @version 1.0.0
 */
public class StubBedrockClient implements BedrockClient {

    /** 送信候補の選択にだけ用いるマッパー */
    private static final JsonMapper jsonMapper = JsonMapper.builder().build();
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
    public boolean stub() {
        return true;
    }

    @Override
    public BedrockResponse converse(BedrockRequest request) {
        String answer = request.userMessage().startsWith("{") ? sample(request.userMessage()) : SAMPLE;
        return new BedrockResponse(List.of(new BedrockResponse.Block("TEXT", answer)),
                "end_turn", 0, 0, 0, null, true);
    }

    /**
     * 各分野の先頭の事実を選び、未記録はnullにする。単独の疎通確認には固定例を使う。
     *
     * @param message
     *     送信を許可した事実
     * @return スタブ用の構造化回答
     */
    private String sample(String message) {
        var facts = jsonMapper.readTree(message);
        if (!facts.path("body").isArray()) {
            return SAMPLE;
        }
        var answer = (ObjectNode) jsonMapper.readTree(SAMPLE);
        answer.set("summary", facts.path("coverage").get(0));
        answer.set("bodyAnalysis", facts.get("body").get(0));
        answer.set("goalAnalysis", facts.path("goals").get(0));
        answer.set("exerciseAnalysis", facts.path("exercise").get(0));
        answer.set("nutritionAnalysis", facts.path("nutrition").get(0));
        answer.set("insufficientData", facts.get("insufficientData"));
        return jsonMapper.writeValueAsString(answer);
    }
}
