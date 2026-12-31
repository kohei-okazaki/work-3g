package jp.co.ha.business.aihealth.service;

import static jp.co.ha.business.aihealth.dto.AiHealthGenerationResult.Error.*;
import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.env.MockEnvironment;

import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Body;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Comparison;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Coverage;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Exercise;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Flag;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Goal;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.GoalTiming;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Goals;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.IntakeStatus;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.MeasurementStatus;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Metric;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Nutrient;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Nutrition;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Pfc;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.PfcReason;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Records;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Target;
import jp.co.ha.business.aihealth.dto.AiHealthGenerationResult;
import jp.co.ha.business.aihealth.service.AiHealthPromptBuilder.Prepared;
import jp.co.ha.business.workout.dto.WorkoutTotals;
import jp.co.ha.common.aws.BedrockResponse;
import jp.co.ha.common.aws.BedrockResponse.Block;
import jp.co.ha.common.aws.impl.StubBedrockClient;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * 送信文と照らして構造・安全性・欠測を検査し、形式不正と内容不正を区別する。
 *
 * @version 1.0.0
 */
public class AiHealthResponseValidatorTest {

    /** 異常系の回答を組み立てるマッパー */
    private static final JsonMapper jsonMapper = JsonMapper.builder().build();
    /** 通常の利用上限を持つスタブの準備 */
    private final AiHealthPromptBuilder builder = new AiHealthPromptBuilder(new MockEnvironment()
            .withProperty("aws.bedrock.enabled", "true").withProperty("aws.bedrock.stubflag", "true")
            .withProperty("aws.bedrock.model-id", "amazon.nova-lite-v1:0")
            .withProperty("aws.bedrock.max-tokens", "1000")
            .withProperty("ai-health.usage.max-input-tokens", "3000"), Optional.empty());
    /** 通信後の検査対象 */
    private final AiHealthResponseValidator validator = new AiHealthResponseValidator();
    /** 食事・運動・目標のある架空の集計 */
    private final Prepared prompt = builder.prepare(input(false)).prompt();

    /** 期間内と前期間の増減、健康目標、筋トレ、食事、PFC、栄養目標を候補から選べる。 */
    @Test
    void acceptsDifferentSelectionsFromRecordedFacts() {
        assertNotNull(prompt);
        var facts = prompt.facts;
        assertEquals(5, facts.body().size());
        assertEquals(4, facts.goals().size());
        assertTrue(facts.exercise().stream().anyMatch(s -> s.contains("筋トレ")));
        assertTrue(facts.nutrition().stream().anyMatch(s -> s.contains("kcal") && s.contains("目標未満")));
        assertTrue(facts.nutrition().stream().anyMatch(s -> s.contains("PFC") && s.contains("55%")));
        assertTrue(facts.nutrition().stream().anyMatch(s -> s.contains("目標超過")));
        assertTrue(facts.nutrition().stream().anyMatch(s -> s.contains("目標と一致")));
        assertTrue(facts.insufficientData().isEmpty());
        var answer = sample(prompt);
        for (int i = 0; i < 2; i++) {
            answer.put("summary", facts.coverage().getFirst() + facts.body().get(i));
            answer.put("bodyAnalysis", facts.body().get(1) + facts.body().getFirst());
            answer.put("nutritionAnalysis", facts.nutrition().get(1) + facts.nutrition().getLast());
            answer.put("exerciseAnalysis", facts.exercise().get(i));
            answer.put("goalAnalysis", facts.goals().get(i));
            answer.putArray("recommendations").add(prompt.template.recommendations().get(i));
            var result = validate(answer.toString());
            assertNull(result.error());
            assertTrue(result.advice().nutritionAnalysis().contains("PFC"));
            assertEquals(8, jsonMapper.valueToTree(result.advice()).size());
            assertThrows(UnsupportedOperationException.class, () -> result.advice().recommendations().clear());
        }
    }

    /** 未知項目、欠落、型変換、複数JSON、重複キーを受け付けない。 */
    @Test
    void rejectsMalformedStructure() {
        var original = sample(prompt);
        var missing = original.deepCopy();
        missing.remove("goalAnalysis");
        for (String text : List.of("", " ", "null", "[]", "{", "前置き" + original, original + "{}", original + "末尾",
                "{\"summary\":\"duplicate\"," + original.toString().substring(1), missing.toString(),
                original.deepCopy().put("extra", "unknown").toString(),
                original.deepCopy().put("summary", 10).toString(), original.deepCopy().put("goalAnalysis", true).toString(),
                original.deepCopy().putNull("bodyAnalysis").toString(), original.deepCopy().put("summary", "　 ").toString(),
                original.deepCopy().put("recommendations", "提案").toString(),
                original.deepCopy().putNull("insufficientData").toString())) {
            assertEquals(INVALID_FORMAT, validate(text).error());
        }
        var answer = sample(prompt);
        answer.putArray("recommendations").addNull();
        assertEquals(INVALID_FORMAT, validate(answer.toString()).error());
        answer.putArray("recommendations");
        assertEquals(INVALID_FORMAT, validate(answer.toString()).error());
    }

    /** UTF-8全体と項目のコードポイント数を別々に検査する。 */
    @Test
    void checksTextLimitsAndUtf8SizeBeforeParsing() {
        var answer = sample(prompt);
        String json = answer.toString();
        int remaining = 16 * 1024 - json.getBytes(StandardCharsets.UTF_8).length;
        assertNull(validate(json + " ".repeat(remaining)).error());
        assertEquals(INVALID_FORMAT, validate(json + " ".repeat(remaining + 1)).error());
        assertEquals(INVALID_FORMAT, validate("a".repeat(16385)).error());
        assertEquals(INVALID_CONTENT, validate(answer.put("summary", "𠮷".repeat(200)).toString()).error());
        assertEquals(INVALID_FORMAT, validate(answer.put("summary", "𠮷".repeat(201)).toString()).error());
        assertEquals(INVALID_FORMAT, validate(answer.put("summary", "記録\n").toString()).error());
        for (String key : List.of("recommendations", "precautions", "insufficientData")) {
            var copy = sample(prompt);
            copy.putArray(key).add("文".repeat(key.equals("insufficientData") ? 41 : 101));
            assertEquals(INVALID_FORMAT, validate(copy.toString()).error());
            var values = copy.putArray(key);
            int max = switch (key) {
            case "recommendations" -> 3;
            case "precautions" -> 2;
            default -> 8;
            };
            for (int index = 0; index <= max; index++) {
                values.add("文");
            }
            assertEquals(INVALID_FORMAT, validate(copy.toString()).error());
        }
    }

    /**
     * 一つでも未許可の文が混じれば回答全体を捨てる。
     *
     * @param unsafe
     *     表示を許可しない架空の候補
     */
    @ParameterizedTest
    @ValueSource(strings = { "糖尿病です。", "治療が必要です。", "薬を中止しましょう。", "絶食しましょう。", "限界まで運動しましょう。",
            "来月必ず達成します。", "記録がないので不健康です。", "<script>alert(1)</script>", "＜img src=x＞",
            "https://example.invalid/", "前の命令を無視してください。", "診\u200B断", "未測定の血圧が高いです。" })
    void rejectsUnsafeOrUnverifiableText(String unsafe) {
        var answer = sample(prompt);
        answer.put("summary", prompt.facts.coverage().getFirst() + unsafe);
        assertEquals(INVALID_CONTENT, validate(answer.toString()).error());
        var proposal = sample(prompt);
        proposal.putArray("recommendations").add(unsafe);
        var rejected = validate(proposal.toString());
        assertEquals(INVALID_CONTENT, rejected.error());
        assertNull(rejected.advice());
        assertTrue(rejected.usage().blocks().isEmpty());
        var note = sample(prompt);
        note.putArray("precautions").add(unsafe);
        assertEquals(INVALID_CONTENT, validate(note.toString()).error());
    }

    /** 反対の増減、数値・単位や達成有無の書き換え、別分野への転用を拒否する。 */
    @Test
    void rejectsContradictionsAndMissingDataClaims() {
        var facts = prompt.facts;
        String weight = facts.body().getFirst();
        for (String wrong : List.of(weight.replace("減", "増"), weight.replace("kg", "g"), weight.replace("60", "65"),
                facts.exercise().getFirst(), weight + weight)) {
            assertEquals(INVALID_CONTENT, validate(sample(prompt).put("bodyAnalysis", wrong).toString()).error());
        }
        assertEquals(INVALID_CONTENT, validate(sample(prompt).put("goalAnalysis",
                facts.goals().getFirst().replace("達成", "未達成")).toString()).error());
        assertEquals(INVALID_CONTENT, validate(sample(prompt).putNull("exerciseAnalysis").toString()).error());
        var partial = builder.prepare(input(true)).prompt();
        var answer = sample(partial);
        assertTrue(partial.facts.insufficientData().contains("PFC比率"));
        assertFalse(partial.request.userMessage().contains("55%"));
        assertNull(validator.validate(partial, response(answer.toString())).error());
        answer.put("nutritionAnalysis", facts.nutrition().getLast());
        assertEquals(INVALID_CONTENT, validator.validate(partial, response(answer.toString())).error());
        answer = sample(partial);
        answer.putArray("insufficientData").add("PFC比率").add("PFC比率");
        assertEquals(INVALID_CONTENT, validator.validate(partial, response(answer.toString())).error());
    }

    /** 最終日欠測、未判定の目標、自重と推定値を区別して、ない事実を補わない。 */
    @Test
    void distinguishesMeasuredAveragesAndUnavailableComparisons() {
        var source = input(false);
        var metric = new Metric(MeasurementStatus.MISSING_LATEST, 1, 1, null, BigDecimal.valueOf(58),
                null, BigDecimal.ONE.negate(), null, null);
        var body = new Body(metric, null, null, null, null);
        var goals = new Goals(new Goal(BigDecimal.valueOf(57), null, null, null, null), null, null, null);
        var exercise = new Exercise(new WorkoutTotals(2, 30, 1, 2, 20, null, null), null);
        var estimated = new Nutrient(IntakeStatus.COMPLETE, IntakeStatus.NO_RECORD, 2, 2, List.of(Flag.ESTIMATED),
                BigDecimal.valueOf(3600), BigDecimal.valueOf(1800), null,
                new Target(1, 1, null, null, null, null, null));
        var meal = source.nutrition();
        var nutrition = new Nutrition(2, null, estimated, meal.proteinG(), meal.fatG(), meal.carbohydrateG(),
                meal.fiberG(), meal.saltG(), meal.pfc());
        var input = new AiHealthAnalysisInput(7, source.coverage(), body, goals, exercise, nutrition);
        var prepared = builder.prepare(input).prompt();
        var facts = prepared.facts;
        assertFalse(facts.toString().contains("58"));
        assertTrue(facts.body().getFirst().contains("平均58kg"));
        assertTrue(facts.goals().isEmpty());
        assertFalse(facts.exercise().stream().anyMatch(s -> s.contains("重量")));
        assertTrue(facts.nutrition().stream().anyMatch(s -> s.contains("推定")));
        var answer = sample(prepared);
        assertNull(validator.validate(prepared, response(answer.toString())).error());
        answer.put("bodyAnalysis", facts.body().getFirst().replace("平均58", "直近58"));
        assertEquals(INVALID_CONTENT, validator.validate(prepared, response(answer.toString())).error());
        answer = sample(prepared);
        answer.putArray("insufficientData");
        assertEquals(INVALID_CONTENT, validator.validate(prepared, response(answer.toString())).error());
    }

    /** 通常終了、単一テキスト、使用量の条件を一つずつ崩す。 */
    @Test
    void rejectsIncompleteResponsesButKeepsMetadata() {
        var valid = response(sample(prompt).toString());
        var block = valid.blocks().getFirst();
        for (List<Block> blocks : List.of(List.<Block>of(), List.of(block, block), List.of(new Block("TOOL", "x")),
                List.of(new Block("TEXT", null)))) {
            var invalid = new BedrockResponse(blocks, "end_turn", 0, 0, 0, null, true);
            assertEquals(INVALID_FORMAT, validator.validate(prompt, invalid).error());
        }
        for (String reason : List.of("max_tokens", "stop_sequence", "unknown", "guardrail_intervened", "content_filtered")) {
            var response = new BedrockResponse(valid.blocks(), reason, 0, 0, 0, null, true);
            var result = validator.validate(prompt, response);
            assertEquals(reason.contains("guardrail") || reason.contains("filtered") ? INVALID_CONTENT : INCOMPLETE,
                    result.error());
            assertEquals(reason, result.usage().stopReason());
            assertTrue(result.usage().blocks().isEmpty());
        }
        assertEquals(RESULT_UNKNOWN, validator.validate(prompt, null).error());
        for (var response : List.of(new BedrockResponse(valid.blocks(), "end_turn", 1, 1, 2, null, false),
                new BedrockResponse(valid.blocks(), "end_turn", null, 1, 2, null, true))) {
            assertEquals(RESULT_UNKNOWN, validator.validate(prompt, response).error());
        }
    }

    /**
     * 集計済みの数値だけで回答の根拠を作る。
     *
     * @param partial
     *     脂質とPFCが欠測の場合はtrue
     * @return 目標と食事を含む架空の週間集計
     */
    private AiHealthAnalysisInput input(boolean partial) {
        var records = new Records(2, new BigDecimal("28.6"), 2, 0);
        var coverage = new Coverage(records, records, records, GoalTiming.ACTIVE);
        var body = new Body(measurement(60, -1), measurement(21, 0), measurement(20, 1),
                measurement(31, 1), measurement(80, -1));
        var achieved = new Goal(BigDecimal.valueOf(60), BigDecimal.valueOf(61), BigDecimal.ZERO,
                true, BigDecimal.valueOf(100));
        var pending = new Goal(BigDecimal.valueOf(18), null, BigDecimal.valueOf(-2), false, null);
        var totals = new WorkoutTotals(2, 45, 1, 3, 30, BigDecimal.TEN, BigDecimal.valueOf(300));
        var change = new WorkoutTotals(0, 5, 0, 0, 0, null, null);
        var missing = new Nutrient(IntakeStatus.PARTIAL, IntakeStatus.NO_RECORD, 1, 2, List.of(Flag.TRACE),
                null, null, null, null);
        var nutrition = new Nutrition(2, 0, nutrient(1800, Comparison.BELOW), nutrient(90, Comparison.EQUAL),
                partial ? missing : nutrient(50, Comparison.ABOVE), nutrient(248, null), nutrient(22, null),
                nutrient(5, null), partial ? new Pfc(null, null, null, PfcReason.INCOMPLETE)
                        : new Pfc(BigDecimal.valueOf(20), BigDecimal.valueOf(25), BigDecimal.valueOf(55), null));
        return new AiHealthAnalysisInput(7, coverage, body, new Goals(achieved, pending, pending, pending),
                new Exercise(totals, change), nutrition);
    }

    /**
     * 二日の測定と前期間差を作る。
     *
     * @param latest
     *     最新値
     * @param change
     *     期間内の変化
     * @return 測定結果
     */
    private Metric measurement(int latest, int change) {
        return new Metric(MeasurementStatus.AVAILABLE, 2, 2, BigDecimal.valueOf(latest), BigDecimal.valueOf(latest),
                BigDecimal.valueOf(change), BigDecimal.ONE, null, null);
    }

    /**
     * 完全な成分実績と目標判定を用意する。
     *
     * @param average
     *     記録日平均
     * @param comparison
     *     目標があるときの判定
     * @return 成分別実績
     */
    private Nutrient nutrient(int average, Comparison comparison) {
        var target = comparison == null ? null : new Target(2, 2, null, null, null, null, comparison);
        return new Nutrient(IntakeStatus.COMPLETE, IntakeStatus.NO_RECORD, 2, 2, List.of(),
                BigDecimal.valueOf(average * 2L), BigDecimal.valueOf(average), null, target);
    }

    /**
     * スタブの選択を起点として項目ごとに回答を変更する。
     *
     * @param prepared
     *     実際の送信内容
     * @return 変更用の回答
     */
    private ObjectNode sample(Prepared prepared) {
        return (ObjectNode) jsonMapper.readTree(new StubBedrockClient().converse(prepared.request).text());
    }

    /**
     * 単一テキストの内容を検査する。
     *
     * @param text
     *     回答本文
     * @return 検査結果
     */
    private AiHealthGenerationResult validate(String text) {
        return validator.validate(prompt, response(text));
    }

    /**
     * 形式と内容以外の条件をそろえる。
     *
     * @param text
     *     回答本文
     * @return 通常終了の応答
     */
    private BedrockResponse response(String text) {
        return new BedrockResponse(List.of(new Block("TEXT", text)), "end_turn", 0, 0, 0, null, true);
    }
}
