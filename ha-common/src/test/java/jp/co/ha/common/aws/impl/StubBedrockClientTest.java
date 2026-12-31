package jp.co.ha.common.aws.impl;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import jp.co.ha.common.aws.BedrockRequest;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * スタブの回答形式と無課金を示すメタデータを確認する。
 *
 * @version 1.0.0
 */
public class StubBedrockClientTest {

    /** 単独の疎通試験では入力本文を含めず、通常終了のテキストを1個だけ返す。 */
    @Test
    void returnsFixedUnbilledAnswer() {
        var client = new StubBedrockClient();
        assertTrue(client.stub());
        var response = client.converse(new BedrockRequest("stub", "instruction", "private-marker", 1000, null));
        assertEquals(response, client.converse(new BedrockRequest("stub", "s", "u", 1000, null)));
        assertEquals(response, client.converse(new BedrockRequest("stub", "s", "{}", 1000, null)));
        assertTrue(response.stub());
        assertEquals(0, response.inputTokens());
        assertEquals(0, response.outputTokens());
        assertEquals(0, response.totalTokens());
        assertNull(response.requestId());
        assertEquals("end_turn", response.stopReason());
        assertEquals(1, response.blocks().size());
        assertEquals("TEXT", response.blocks().getFirst().type());
        assertFalse(response.text().contains("private-marker"));
        assertTrue(response.text().getBytes(StandardCharsets.UTF_8).length <= 16 * 1024);
        var json = JsonMapper.builder().build().readTree(response.text());
        assertEquals(8, json.size());
        Map.of("summary", 200, "bodyAnalysis", 240, "goalAnalysis", 160,
                "exerciseAnalysis", 160, "nutritionAnalysis", 200)
                .forEach((key, limit) -> assertText(json.get(key), limit));
        for (String key : List.of("recommendations", "precautions", "insufficientData")) {
            assertTrue(json.get(key).isArray());
        }
        var recommendations = json.get("recommendations");
        assertTrue(recommendations.size() >= 1 && recommendations.size() <= 3);
        recommendations.forEach(item -> assertText(item, 100));
        assertTrue(json.get("precautions").size() <= 2);
        json.get("precautions").forEach(item -> assertText(item, 100));
        assertTrue(json.get("insufficientData").isEmpty());
    }

    /** 健康分析では記録のない分野をnullにし、選択対象以外の項目やシステム文を回答に含めない。 */
    @Test
    void reflectsOnlyAvailableTopics() {
        var message = """
                {"period":7,"coverage":["記録状況。"],"body":["体重の記録。"],"goals":[],
                 "exercise":[],"nutrition":["食事の記録。"],"insufficientData":["健康目標","運動"],
                 "other":"private-marker"}
                """;
        var response = new StubBedrockClient().converse(
                new BedrockRequest("stub", "system-marker", message, 1000, null));
        var json = JsonMapper.builder().build().readTree(response.text());
        assertTrue(json.get("goalAnalysis").isNull());
        assertTrue(json.get("exerciseAnalysis").isNull());
        assertText(json.get("nutritionAnalysis"), 200);
        assertEquals(2, json.get("insufficientData").size());
        assertFalse(response.text().contains("marker"));
        assertTrue(response.stub());
        assertEquals(0, response.totalTokens());
    }

    /**
     * 空欄と Unicode コードポイント数の上限を検査する。
     *
     * @param node
     *     文字列項目
     * @param limit
     *     許容する最大文字数
     */
    private void assertText(JsonNode node, int limit) {
        assertTrue(node.isString());
        String text = node.asString();
        assertFalse(text.isBlank());
        assertTrue(text.codePointCount(0, text.length()) <= limit);
    }
}
