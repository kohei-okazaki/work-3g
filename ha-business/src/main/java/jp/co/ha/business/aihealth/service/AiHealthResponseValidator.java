package jp.co.ha.business.aihealth.service;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

import jp.co.ha.business.aihealth.dto.AiHealthAdvice;
import jp.co.ha.business.aihealth.dto.AiHealthGenerationResult;
import jp.co.ha.business.aihealth.dto.AiHealthGenerationResult.Error;
import jp.co.ha.business.aihealth.service.AiHealthPromptBuilder.Prepared;
import jp.co.ha.common.aws.BedrockResponse;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 単一の通常応答だけを読み取り、分野ごとの事実と許可された提案以外を棄却する。
 *
 * @version 1.0.0
 */
@Component
public class AiHealthResponseValidator {

    /** 途中の重複キーとオブジェクト後の余分な値を受け付けない */
    private static final JsonMapper jsonMapper = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();
    /** nullを許す分野もキーは必須 */
    private static final Set<String> KEYS = Set.of("summary", "bodyAnalysis", "goalAnalysis", "exerciseAnalysis",
            "nutritionAnalysis", "recommendations", "precautions", "insufficientData");
    /** 解析前の本文上限（UTF-8） */
    private static final int MAX_BYTES = 16 * 1024;

    /**
     * 本文の検査前に終了条件と使用量を確認し、失敗時にも精算用の情報を残す。
     *
     * @param prompt
     *     実際に送信した要求
     * @param response
     *     通信結果
     * @return 精算情報と検証結果
     */
    AiHealthGenerationResult validate(Prepared prompt, BedrockResponse response) {
        if (response == null || response.stub() != prompt.stub() || !response.hasValidUsage()) {
            return new AiHealthGenerationResult(null, Error.RESULT_UNKNOWN, response);
        }
        if (!"end_turn".equals(response.stopReason())) {
            boolean filtered = "content_filtered".equals(response.stopReason())
                    || "guardrail_intervened".equals(response.stopReason());
            return new AiHealthGenerationResult(null, filtered ? Error.INVALID_CONTENT : Error.INCOMPLETE, response);
        }
        if (response.blocks().size() != 1 || !"TEXT".equals(response.blocks().getFirst().type())) {
            return new AiHealthGenerationResult(null, Error.INVALID_FORMAT, response);
        }
        var advice = parse(response.blocks().getFirst().text());
        if (advice == null) {
            return new AiHealthGenerationResult(null, Error.INVALID_FORMAT, response);
        }
        if (!supported(prompt, advice)) {
            return new AiHealthGenerationResult(null, Error.INVALID_CONTENT, response);
        }
        return new AiHealthGenerationResult(advice, null, response);
    }

    /**
     * JSONの型変換を許さず、構造、文字数、配列件数を先に検証する。
     *
     * @param text
     *     未検証の単一テキスト
     * @return 形式検査済みの回答。不正時はnull
     */
    private AiHealthAdvice parse(String text) {
        if (text == null || text.length() > MAX_BYTES || text.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            return null;
        }
        try {
            var root = jsonMapper.readTree(text);
            if (!root.isObject() || !KEYS.equals(root.propertyNames())) {
                return null;
            }
            return new AiHealthAdvice(string(root.get("summary"), 200, false),
                    string(root.get("bodyAnalysis"), 240, false),
                    string(root.get("goalAnalysis"), 160, true),
                    string(root.get("exerciseAnalysis"), 160, true),
                    string(root.get("nutritionAnalysis"), 200, true),
                    array(root.get("recommendations"), 1, 3, 100),
                    array(root.get("precautions"), 0, 2, 100),
                    array(root.get("insufficientData"), 0, 8, 40));
        } catch (JacksonException | IllegalArgumentException _) {
            // 例外の本文抜粋は記録せず、呼出元に固定の形式不正を返す。
            return null;
        }
    }

    /**
     * 文字列の前後の空白を除き、合成文字を正規化する。制御文字を空白扱いで取り除かない。
     *
     * @param node
     *     入力項目
     * @param limit
     *     最大コードポイント数
     * @param nullable
     *     分野が未記録の場合にnullを許すか
     * @return 検証した文字列または許可したnull
     * @throws IllegalArgumentException
     *     項目の型または文字列が不正な場合
     */
    private String string(JsonNode node, int limit, boolean nullable) {
        if (nullable && node.isNull()) {
            return null;
        }
        if (!node.isString() || node.asString().codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("文字列形式不正");
        }
        String value = node.asString().strip();
        if (value.isEmpty() || value.codePointCount(0, value.length()) > limit) {
            throw new IllegalArgumentException("文字数不正");
        }
        return Normalizer.normalize(value, Normalizer.Form.NFC);
    }

    /**
     * 要素単位にも文字数・型の制約を適用する。
     *
     * @param node
     *     配列項目
     * @param min
     *     最小件数
     * @param max
     *     最大件数
     * @param limit
     *     要素の最大コードポイント数
     * @return 形式確認済みの各要素
     * @throws IllegalArgumentException
     *     配列または要素の形式が不正な場合
     */
    private List<String> array(JsonNode node, int min, int max, int limit) {
        if (!node.isArray() || node.size() < min || node.size() > max) {
            throw new IllegalArgumentException("配列形式不正");
        }
        var items = new ArrayList<String>();
        for (var item : node) {
            items.add(string(item, limit, false));
        }
        return items;
    }

    /**
     * 診断、過剰な助言、根拠のない数字やHTML等を未知の表現ごと拒否する。欠測名は順不同で照合する。
     *
     * @param prompt
     *     数値、判定と利用可能な表現の根拠
     * @param advice
     *     形式検査済みの回答
     * @return すべての項目を確認できたらtrue
     */
    private boolean supported(Prepared prompt, AiHealthAdvice advice) {
        var facts = prompt.facts;
        var summary = new ArrayList<>(facts.coverage());
        summary.addAll(facts.body());
        summary.addAll(facts.goals());
        summary.addAll(facts.exercise());
        summary.addAll(facts.nutrition());
        return sentences(advice.summary(), summary)
                && sentences(advice.bodyAnalysis(), facts.body())
                && sentences(advice.goalAnalysis(), facts.goals())
                && sentences(advice.exerciseAnalysis(), facts.exercise())
                && sentences(advice.nutritionAnalysis(), facts.nutrition())
                && prompt.template.recommendations().containsAll(advice.recommendations())
                && prompt.template.precautions().containsAll(advice.precautions())
                && advice.insufficientData().size() == facts.insufficientData().size()
                && advice.insufficientData().containsAll(facts.insufficientData());
    }

    /**
     * 一文ずつ送信した分野の中から選べるようにし、文の追加、数値・単位・増減の書き換えを許さない。
     *
     * @param text
     *     検査対象。記録のない分野のみnull
     * @param facts
     *     その分野の事実
     * @return すべての文が一度ずつ根拠に合致したらtrue
     */
    private boolean sentences(String text, List<String> facts) {
        if (text == null) {
            return facts.isEmpty();
        }
        var remaining = new HashSet<>(facts);
        for (String sentence : text.split("(?<=。)")) {
            if (!remaining.remove(sentence)) {
                return false;
            }
        }
        return true;
    }
}
