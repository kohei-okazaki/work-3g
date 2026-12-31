package jp.co.ha.business.aihealth.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import org.springframework.boot.context.properties.bind.BindException;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput;
import jp.co.ha.business.aihealth.dto.AiHealthGenerationResult.Error;
import jp.co.ha.common.aws.BedrockProperties;
import jp.co.ha.common.aws.BedrockRequest;
import jp.co.ha.common.log.annotation.Ignore;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * 週月共通の版付き指示と送信を許可した集計を分離し、予約前にトークン上限を検査する。
 *
 * @version 1.0.0
 */
@Component
public class AiHealthPromptBuilder {

    /** アプリ別の表示用変換を適用しない送信用マッパー */
    private static final JsonMapper jsonMapper = JsonMapper.builder().build();
    /** 送信モードと予約に使う上限の読み取り元 */
    private final Environment environment;
    /** 実通信の接続条件を満たす場合だけ登録される設定 */
    private final Optional<BedrockProperties> connection;

    /**
     * 停止中のアプリからも依存できるよう実通信設定を任意にする。
     *
     * @param environment
     *     実行環境
     * @param connection
     *     実通信設定
     */
    AiHealthPromptBuilder(Environment environment, Optional<BedrockProperties> connection) {
        this.environment = environment;
        this.connection = connection;
    }

    /**
     * 送信する文字列を確定してから上界を判定する。準備中には外部接続しない。
     *
     * @param input
     *     集計のうち送信を許可する専用DTO
     * @return 準備結果
     */
    Preparation prepare(AiHealthAnalysisInput input) {
        AiHealthFacts facts;
        try {
            facts = AiHealthFacts.from(input);
        } catch (IllegalArgumentException _) {
            return new Preparation(null, Error.INSUFFICIENT_DATA);
        }
        if (facts == null) {
            return new Preparation(null, Error.INSUFFICIENT_DATA);
        }
        boolean stub = connection.isEmpty();
        if (!"true".equalsIgnoreCase(environment.getProperty("aws.bedrock.enabled"))
                || !Boolean.toString(stub).equalsIgnoreCase(environment.getProperty("aws.bedrock.stubflag"))) {
            return new Preparation(null, Error.MODEL_UNAVAILABLE);
        }
        try (var resource = new ClassPathResource("aihealth/advice.json").getInputStream()) {
            Template template = jsonMapper.readValue(resource, Template.class);
            var binder = Binder.get(environment);
            Integer limit = binder.bind("ai-health.usage.max-input-tokens", Integer.class).orElse(null);
            Integer output = binder.bind("aws.bedrock.max-tokens", Integer.class).orElse(null);
            String model = environment.getProperty("aws.bedrock.model-id");
            if (model == null || model.isBlank() || output == null || output <= 0 || limit == null || limit <= 0
                    || connection.filter(p -> !p.isValid() || !model.equals(p.modelId())
                            || output != p.maxTokens()).isPresent()) {
                return new Preparation(null, Error.MODEL_UNAVAILABLE);
            }
            String system = String.join("\n", template.instructions())
                    + "\nrecommendations=" + jsonMapper.writeValueAsString(template.recommendations())
                    + "\nprecautions=" + jsonMapper.writeValueAsString(template.precautions());
            String user = jsonMapper.writeValueAsString(facts);
            var request = new BedrockRequest(model, system, user, output,
                    connection.map(BedrockProperties::temperature).orElse(null));
            int overhead = stub ? 0 : verifiedOverhead(model, template.version(), binder);
            if (overhead < 0) {
                return new Preparation(null, Error.INPUT_BOUND_UNKNOWN);
            }
            long bound = (long) system.getBytes(StandardCharsets.UTF_8).length
                    + user.getBytes(StandardCharsets.UTF_8).length + overhead;
            if (bound > limit) {
                return new Preparation(null, Error.INPUT_LIMIT_EXCEEDED);
            }
            return new Preparation(new Prepared(request, facts, template, (int) bound, stub), null);
        } catch (IOException | JacksonException | BindException _) {
            return new Preparation(null, Error.MODEL_UNAVAILABLE);
        }
    }

    /**
     * 1バイト当たり最大1トークンと付加分を事前確認した組合せだけに限定する。未確認の既定値は置かない。
     *
     * @param model
     *     送信先モデルまたは国内推論プロファイル
     * @param version
     *     回答定義を含む指示の版
     * @param binder
     *     確認済み上界の読み取り元
     * @return モデル固有の付加分。未確認は負数
     */
    private int verifiedOverhead(String model, String version, Binder binder) {
        Integer overhead = binder.bind("ai-health.input-bound.overhead-tokens", Integer.class).orElse(null);
        return overhead != null && overhead > 0 && model.equals(environment.getProperty("ai-health.input-bound.model-id"))
                && version.equals(environment.getProperty("ai-health.input-bound.prompt-version")) ? overhead : -1;
    }

    /**
     * 週月共通の指示と許可する提案・注意事項。
     *
     * @param version
     *     指示と出力定義の版
     * @param instructions
     *     入出力の形式と禁止事項
     * @param recommendations
     *     提案の候補
     * @param precautions
     *     注意事項の候補
     * @version 1.0.0
     */
    public record Template(String version, List<String> instructions, List<String> recommendations,
            List<String> precautions) {

        /**
         * 検証時にも同じ指示を参照する。
         *
         * @param version
         *     送信に使うプロンプト版
         * @param instructions
         *     システム指示
         * @param recommendations
         *     提案の許可リスト
         * @param precautions
         *     注意事項の許可リスト
         */
        public Template {
            instructions = List.copyOf(instructions);
            recommendations = List.copyOf(recommendations);
            precautions = List.copyOf(precautions);
        }
    }

    /**
     * 利用枠の予約に進めるかを示す。
     *
     * @param prompt
     *     準備済み要求。失敗時はnull
     * @param error
     *     送信前の失敗区分。成功時はnull
     * @version 1.0.0
     */
    public record Preparation(Prepared prompt, Error error) {
    }

    /**
     * 上限確認済みの要求。外部から送信本文を組み替えられないよう構築元を限定する。
     *
     * @version 1.0.0
     */
    public static final class Prepared {

        /** 設定を含め確定した送信内容 */
        @Ignore
        final BedrockRequest request;
        /** 回答を照合する根拠 */
        @Ignore
        final AiHealthFacts facts;
        /** 送信時と同一版の制約 */
        @Ignore
        final Template template;
        /** 予約前に検証した入力の上界 */
        private final int inputBound;
        /** 実通信とスタブの取り違えを防ぐ区分 */
        private final boolean stub;

        /**
         * 送信と検証に用いる情報を一緒に確定する。
         *
         * @param request
         *     送信先と本文
         * @param facts
         *     入力根拠
         * @param template
         *     使用した指示
         * @param inputBound
         *     入力上界
         * @param stub
         *     スタブ区分
         */
        private Prepared(BedrockRequest request, AiHealthFacts facts, Template template, int inputBound, boolean stub) {
            this.request = request;
            this.facts = facts;
            this.template = template;
            this.inputBound = inputBound;
            this.stub = stub;
        }

        /**
         * 同一入力の照合に用いる版を返す。
         *
         * @return プロンプト版
         */
        public String version() {
            return template.version();
        }

        /**
         * 料金版と照合する推論先を返す。
         *
         * @return モデルIDまたは国内プロファイルID
         */
        public String modelId() {
            return request.modelId();
        }

        /**
         * 予約時に検査する上界を返す。
         *
         * @return 入力トークン数の上界
         */
        public int inputBound() {
            return inputBound;
        }

        /**
         * 予約と推論で共用する上限を返す。
         *
         * @return 最大出力トークン数
         */
        public int outputLimit() {
            return request.maxTokens();
        }

        /**
         * 通信許可と突合する区分を返す。
         *
         * @return スタブならtrue
         */
        public boolean stub() {
            return stub;
        }
    }
}
