package jp.co.ha.api;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultMatcher;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import com.networknt.schema.InputFormat;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;

/**
 * 一般APIのリクエストとレスポンスを同じOpenAPI契約で検証する。
 *
 * @version 1.0.0
 */
public class ApiContract {

    /** ビルド時に取り込んだ一般APIの契約 */
    private final JsonNode openApi;

    /**
     * OpenAPIを読み込む。
     *
     * @throws IOException
     *     契約を読み込めなかった場合
     */
    public ApiContract() throws IOException {
        try (var stream = new ClassPathResource("contracts/health-api/openapi.yaml").getInputStream()) {
            openApi = new YAMLMapper().readTree(stream);
        }
    }

    /**
     * 正常なリクエスト本文と全レスポンスのメディアタイプ・本文を操作ごとの契約と照合する。
     *
     * @param path
     *     OpenAPI上のパス
     * @return 契約を検証する処理
     */
    public ResultMatcher matches(String path) {
        return result -> {
            var request = result.getRequest();
            var response = result.getResponse();
            content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON).match(result);
            var operation = openApi.path("paths").path(path).path(request.getMethod().toLowerCase(java.util.Locale.ROOT));
            if (response.getStatus() == 200 && operation.has("requestBody")) {
                var body = operation.path("requestBody");
                var bytes = request.getContentAsByteArray();
                if (bytes == null || bytes.length == 0) {
                    assertFalse(body.path("required").asBoolean(), "必須のリクエスト本文がありません");
                } else {
                    validateBody(body, new String(bytes, StandardCharsets.UTF_8));
                }
            }
            var definition = operation.path("responses").path(Integer.toString(response.getStatus()));
            if (definition.has("$ref")) {
                definition = openApi.at(definition.path("$ref").asText().substring(1));
            }
            validateBody(definition, response.getContentAsString(StandardCharsets.UTF_8));
        };
    }

    /**
     * 共通スキーマを含めた JSON Schema で検証する。
     *
     * @param definition
     *     要求または応答定義
     * @param body
     *     JSON本文
     */
    private void validateBody(JsonNode definition, String body) {
        var schema = definition.path("content").path("application/json").path("schema");
        assertTrue(schema.isObject());
        ObjectNode root = schema.deepCopy();
        root.set("components", openApi.path("components"));
        var registry = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12);
        assertTrue(registry.getSchema(root).validate(body, InputFormat.JSON).isEmpty());
    }
}
