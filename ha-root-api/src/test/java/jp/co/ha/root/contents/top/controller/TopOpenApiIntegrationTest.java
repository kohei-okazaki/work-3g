package jp.co.ha.root.contents.top.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import com.networknt.schema.InputFormat;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.top.dto.OperationSummary;
import jp.co.ha.business.top.dto.RecentOperations;
import jp.co.ha.business.top.service.OperationOverviewService;
import jp.co.ha.business.top.service.RegistrationSummaryService;
import jp.co.ha.db.dto.CompositeMonthlyRegData;
import jp.co.ha.db.dto.RecentApiError;
import jp.co.ha.db.dto.RecentInquiry;
import jp.co.ha.db.dto.RecentJobExecution;
import jp.co.ha.root.contents.top.service.impl.TopApiServiceImpl;

/**
 * 運用概要の新旧 API の MVC 応答を管理 API の OpenAPI 3.1 定義に照合する。
 *
 * @version 1.0.0
 */
@Tag("integration")
public class TopOpenApiIntegrationTest {

    /** 設計書から読み込んだ管理 API 契約 */
    private static JsonNode openApi;

    /**
     * 管理 API の契約をテスト用の複製を介さずに読み込む。
     *
     * @throws IOException
     *     契約を読み込めない場合
     */
    @BeforeAll
    static void loadContract() throws IOException {
        try (var stream = new ClassPathResource("contracts/root-api/openapi.yaml").getInputStream()) {
            openApi = new YAMLMapper().readTree(stream);
        }
    }

    /**
     * HTTP メソッド・パス・ステータスごとの契約に従って実際の JSON 応答を検証する。
     *
     * @param path
     *     対象の GET パス
     * @param month
     *     集計する年月。年月を受け取らない場合は null
     * @param expectedStatus
     *     期待する HTTP ステータス
     * @throws Exception
     *     HTTP 要求または契約の検証に失敗した場合
     */
    @ParameterizedTest
    @CsvSource({
            "/api/root/top,202402,200",
            "/api/root/top/dashboard_user,202402,200",
            "/api/root/top/healthinfo,202402,200",
            "/api/root/top/summary,,200",
            "/api/root/top/apidata,202402,200",
            "/api/root/top/apidata,202413,400",
            "/api/root/top/recent,,200"
    })
    void matchesResponseSchema(String path, String month, int expectedStatus) throws Exception {
        var service = mock(OperationOverviewService.class);
        var date = LocalDateTime.of(2024, 2, 29, 23, 59, 59);
        when(service.summary()).thenReturn(new OperationSummary(1200, 4, 2, 0));
        when(service.apiRequests(YearMonth.of(2024, 2)))
                .thenReturn(List.of(new CompositeMonthlyRegData(123, date.toLocalDate())));
        when(service.recent()).thenReturn(new RecentOperations(
                List.of(new RecentInquiry(42L, "操作について", "00", "未対応", date)),
                List.of(new RecentJobExecution("job", "STARTED", date, null),
                        new RecentJobExecution("job", null, null, null)),
                List.of(new RecentApiError("api", "GET", 400, date),
                        new RecentApiError("api", "POST", 599, date))));
        var mvc = MockMvcBuilders.standaloneSetup(new TopApiController(null, mock(SlackApiComponent.class),
                new TopApiServiceImpl(mock(RegistrationSummaryService.class), service))).build();
        var request = get(path);
        if (month != null) {
            request.param("date", month);
        }
        var response = mvc.perform(request).andExpect(status().is(expectedStatus))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse();

        var definition = openApi.path("paths").path(path).path("get").path("responses")
                .path(Integer.toString(expectedStatus));
        if (definition.has("$ref")) {
            definition = openApi.at(definition.get("$ref").asText().substring(1));
        }
        var schema = definition.path("content").path("application/json").path("schema");
        assertTrue(schema.isObject(), () -> "レスポンス定義なし " + path);
        ObjectNode root = schema.deepCopy();
        root.set("components", openApi.path("components"));
        var registry = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12);
        var errors = registry.getSchema(root).validate(response.getContentAsString(), InputFormat.JSON);
        assertTrue(errors.isEmpty(), errors::toString);
    }
}
