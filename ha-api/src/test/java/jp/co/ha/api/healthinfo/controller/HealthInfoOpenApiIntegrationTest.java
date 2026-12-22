package jp.co.ha.api.healthinfo.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.beans.BeanUtils.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;

import jp.co.ha.api.exception.RestApiExceptionHandler;
import jp.co.ha.api.healthinfo.service.impl.HealthInfoRegistApiServiceImpl;
import jp.co.ha.business.api.node.response.BasicHealthInfoCalcApiResponse;
import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.component.BasicHealthInfoCalcApiComponent;
import jp.co.ha.business.db.crud.BmiRangeMtSearchService;
import jp.co.ha.business.db.crud.HealthInfoWriteService;
import jp.co.ha.business.healthinfo.calculator.HealthMeasurementCalculator;
import jp.co.ha.business.healthinfo.service.impl.HealthApiAccessServiceImpl;
import jp.co.ha.business.healthinfo.service.impl.HealthApiKeyDigest;
import jp.co.ha.business.healthinfo.service.impl.HealthRegistrationServiceImpl;
import jp.co.ha.business.user.service.DashboardUserService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.db.entity.BmiRangeMt;
import jp.co.ha.db.entity.DashboardUserInfo;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.mapper.HealthApiKeyMapper;

/**
 * 実際のMVCのJSON応答と、詳細設計にある健康管理APIのOpenAPI定義を照合する。
 *
 * @version 1.0.0
 */
@Tag("integration")
public class HealthInfoOpenApiIntegrationTest {

    /** OpenAPIとMVCで使用する登録ルートのテンプレート。 */
    private static final String HEALTH_INFO_PATH = "/api/{seq_user_id}/healthinfo";
    /** 利用者のAPIキーを照合するためのテスト用固定値。 */
    private static final String API_KEY = "0123456789abcdef".repeat(4);

    /** このテストの検証に使うファクトリー。 */
    private ValidatorFactory validatorFactory = Validation.buildDefaultValidatorFactory();
    /** OpenAPI 3.1のJSON Schema方言を検証するレジストリー。 */
    private final SchemaRegistry SCHEMAS = SchemaRegistry
            .withDefaultDialect(SpecificationVersion.DRAFT_2020_12);
    /** 登録サービスが最終的に保存処理へ到達したことを確認するモック。 */
    private HealthInfoWriteService healthInfoWriteService = mock(
            HealthInfoWriteService.class);
    /** リポジトリのOpenAPI定義を読み込んだツリー。 */
    private JsonNode openApi;
    /** 実コントローラーと例外ハンドラーを呼び出すMVC。 */
    private MockMvc mvc;

    /** テスト実行後にバリデーションのリソースを解放する。 */
    @AfterEach
    void closeValidatorFactory() {
        validatorFactory.close();
    }

    /**
     * 定義を読み込み、外部依存を差し替えたMVCを用意する。
     *
     * @throws IOException
     *     OpenAPI定義の読み込みに失敗した場合
     * @throws BaseException
     *     計算APIのスタブを準備できない場合
     */
    @BeforeEach
    void setUp() throws IOException, BaseException {
        try (var stream = new ClassPathResource("contracts/health-api/openapi.yaml")
                .getInputStream()) {
            openApi = new YAMLMapper().readTree(stream);
        }
        var controller = new HealthInfoRegistApiController(
                new BeanValidator(validatorFactory.getValidator()),
                dashboardUserRegistrationService());
        var advice = new RestApiExceptionHandler(new StaticMessageSource(),
                mock(SlackApiComponent.class));
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(advice).build();
    }

    /**
     * 登録入力と、業務サービスが作る登録成功応答をOpenAPIへ照合する。
     *
     * @throws Exception
     *     MVCリクエストの実行に失敗した場合
     */
    @Test
    void registrationSuccessMatchesOpenApi() throws Exception {
        String input = """
                {"height":170.5,"weight":65.2}
                """;
        validateBody(operation(HEALTH_INFO_PATH, "post").path("requestBody"), input);

        mvc.perform(post(HEALTH_INFO_PATH, 1L).header("Api-Key", API_KEY)
                .contentType(MediaType.APPLICATION_JSON).content(input))
                .andExpect(status().isOk())
                .andExpect(matchesResponse(HEALTH_INFO_PATH, "post"))
                .andExpect(jsonPath("$.user.seq_user_id").value(1))
                .andExpect(jsonPath("$.health_info.seq_health_info_id").value(100));
        verify(healthInfoWriteService).create(any(HealthInfo.class));
    }

    /**
     * 体組成を含む契約を検査し、自動計算と範囲外での書込抑止を確認する。
     *
     * @throws Exception
     *     MVCのリクエストに失敗した場合
     */
    @Test
    void registersComposition() throws Exception {
        String input = """
                {"height":170.5,"weight":65.2,"body_fat_percentage":20,"muscle_mass":31,"waist_circumference":80}
                """;
        validateBody(operation(HEALTH_INFO_PATH, "post").path("requestBody"), input);
        mvc.perform(post(HEALTH_INFO_PATH, 1L).header("Api-Key", API_KEY)
                .contentType(MediaType.APPLICATION_JSON).content(input))
                .andExpect(status().isOk())
                .andExpect(matchesResponse(HEALTH_INFO_PATH, "post"))
                .andExpect(jsonPath("$.health_info.body_fat_mass").value(13.04))
                .andExpect(jsonPath("$.health_info.lean_body_mass").value(52.16))
                .andExpect(jsonPath("$.health_info.muscle_mass").value(31));
        mvc.perform(post(HEALTH_INFO_PATH, 1L).header("Api-Key", API_KEY)
                .contentType(MediaType.APPLICATION_JSON).content(input.replace(":31", ":80")))
                .andExpect(status().isBadRequest());
        verify(healthInfoWriteService).create(any(HealthInfo.class));
    }

    /**
     * 必須項目が欠落した場合のエラー応答が公開された400契約を満たし、保存へ進まないことを確認する。
     *
     * @throws Exception
     *     MVCリクエストの実行に失敗した場合
     */
    @Test
    void invalidRegistrationMatchesOpenApiError() throws Exception {
        String incomplete = "{\"weight\":65.2}";
        var requestSchema = jsonSchema(
                operation(HEALTH_INFO_PATH, "post").path("requestBody"));
        assertFalse(requestSchema.validate(incomplete, InputFormat.JSON).isEmpty());

        mvc.perform(post(HEALTH_INFO_PATH, 1L).header("Api-Key", API_KEY)
                .contentType(MediaType.APPLICATION_JSON).content(incomplete))
                .andExpect(status().isBadRequest())
                .andExpect(matchesResponse(HEALTH_INFO_PATH, "post"))
                .andExpect(jsonPath("$.error.code").value("CW0017"));
        verifyNoInteractions(healthInfoWriteService);
    }

    /**
     * 実サービスに利用者、計算結果、BMI区分と採番済みIDを供給する。
     *
     * @return 境界の依存だけを差し替えた登録サービス
     * @throws BaseException
     *     計算APIのスタブを準備できない場合
     */
    private HealthInfoRegistApiServiceImpl dashboardUserRegistrationService() throws BaseException {
        var users = mock(DashboardUserService.class);
        var user = new DashboardUserInfo();
        var keys = mock(HealthApiKeyMapper.class);
        when(keys.findExternalDigest(1L)).thenReturn(HexFormat.of().formatHex(HealthApiKeyDigest.of(API_KEY)));
        when(users.findApiUsableById(1L)).thenReturn(Optional.of(user));
        var log = mock(ApiLogComponent.class);
        when(log.transactionId()).thenReturn("contract-transaction");
        var calculator = mock(BasicHealthInfoCalcApiComponent.class);
        var calculated = new BasicHealthInfoCalcApiResponse();
        var metrics = new BasicHealthInfoCalcApiResponse.BasicHealthInfo();
        metrics.setBmi(new BigDecimal("22.428"));
        metrics.setStandardWeight(new BigDecimal("63.954"));
        calculated.setBasicHealthInfo(metrics);
        when(calculator.callBasicHealthInfoCalcApi(any(), eq("contract-transaction")))
                .thenReturn(calculated);
        var ranges = mock(BmiRangeMtSearchService.class);
        var range = new BmiRangeMt();
        range.setSeqBmiRangeMtId(1L);
        range.setRangeMin(18);
        range.setRangeMax(25);
        when(ranges.findAll()).thenReturn(List.of(range));
        doAnswer(call -> {
            HealthInfo info = call.getArgument(0);
            info.setSeqHealthInfoId(100L);
            return null;
        }).when(healthInfoWriteService).create(any(HealthInfo.class));
        var access = instantiateClass(getResolvableConstructor(HealthApiAccessServiceImpl.class),
                users, keys);
        var service =
                new HealthInfoRegistApiServiceImpl(access,
                        new HealthRegistrationServiceImpl(log,
                                new HealthMeasurementCalculator(ranges, calculator), healthInfoWriteService));
        return service;
    }

    /**
     * パスとHTTPメソッドからOpenAPIの操作定義を取得する。
     *
     * @param path
     *     OpenAPIで定義したパス
     * @param method
     *     小文字のHTTPメソッド
     * @return 該当する操作定義
     */
    private JsonNode operation(String path, String method) {
        var operation = openApi.path("paths").path(path).path(method);
        assertTrue(operation.isObject(),
                () -> "OpenAPI operation is missing: " + method + " " + path);
        return operation;
    }

    /**
     * HTTPステータスとメディア型に対応するスキーマで、実際のMVC応答を検証する。
     *
     * @param path
     *     OpenAPIで定義したパス
     * @param method
     *     小文字のHTTPメソッド
     * @return MVC応答を照合するアサーション
     */
    private ResultMatcher matchesResponse(String path, String method) {
        return result -> {
            var response = result.getResponse();
            assertNotNull(response.getContentType());
            assertTrue(MediaType.APPLICATION_JSON.isCompatibleWith(
                    MediaType.parseMediaType(response.getContentType())));
            var content = operation(path, method).path("responses")
                    .path(Integer.toString(response.getStatus()));
            if (content.has("$ref")) {
                var reference = content.get("$ref").asText();
                assertTrue(reference.startsWith("#/"), reference);
                content = openApi.at(reference.substring(1));
            }
            validateBody(content, response.getContentAsString());
        };
    }

    /**
     * JSON本文を対応するスキーマに照合し、スキーマ内のcomponents参照を解決する。
     *
     * @param content
     *     OpenAPIの要求または応答の定義
     * @param json
     *     照合するJSON本文
     */
    private void validateBody(JsonNode content, String json) {
        var errors = jsonSchema(content).validate(json, InputFormat.JSON);
        assertTrue(errors.isEmpty(), errors::toString);
    }

    /**
     * 本文のJSON SchemaとOpenAPIのcomponentsを組み立てる。
     *
     * @param content
     *     OpenAPIの要求または応答の定義
     * @return ローカル参照を解決できるスキーマ
     */
    private Schema jsonSchema(JsonNode content) {
        var schema = content.path("content").path("application/json").path("schema");
        assertTrue(schema.isObject(), () -> "JSON Schema is missing: " + content);
        ObjectNode root = schema.deepCopy();
        root.set("components", openApi.path("components"));
        return SCHEMAS.getSchema(root);
    }
}
