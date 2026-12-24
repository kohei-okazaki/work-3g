package jp.co.ha.api.workout.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.beans.BeanUtils.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import com.networknt.schema.InputFormat;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import jp.co.ha.api.workout.service.impl.WorkoutApiServiceImpl;
import jp.co.ha.business.healthinfo.service.impl.HealthApiAccessServiceImpl;
import jp.co.ha.business.healthinfo.service.impl.HealthApiKeyDigest;
import jp.co.ha.business.user.service.DashboardUserService;
import jp.co.ha.business.workout.WorkoutException;
import jp.co.ha.business.workout.dto.ExerciseInput;
import jp.co.ha.business.workout.dto.ExerciseInputDefinition;
import jp.co.ha.business.workout.dto.WorkoutInput;
import jp.co.ha.business.workout.dto.WorkoutPage;
import jp.co.ha.business.workout.dto.WorkoutRecord;
import jp.co.ha.business.workout.service.WorkoutService;
import jp.co.ha.db.dto.ExerciseDefinition;
import jp.co.ha.db.dto.WorkoutSummary;
import jp.co.ha.db.entity.DashboardUserInfo;
import jp.co.ha.db.mapper.HealthApiKeyMapper;

/**
 * 運動 API の全経路で本人確認、共通サービスへの引き渡しと OpenAPI 契約を確認する。
 *
 * @version 1.0.0
 */
public class WorkoutApiControllerTest {

    /** 運動実績のパス */
    private static final String WORKOUTS = "/api/{seq_user_id}/workouts";
    /** 個別実績のパス */
    private static final String DETAIL = WORKOUTS + "/{id}";
    /** 種目のパス */
    private static final String EXERCISES = "/api/{seq_user_id}/exercises";
    /** 試験用の提示値 */
    private static final String KEY = "a1".repeat(32);
    /** 試験用の運動実績 */
    private static final String INPUT = """
            {"date":"2025-12-29","exercises":[{"exercise_id":11,"minutes":15,"steps":1500}]}
            """;
    /** 本人の運動操作権限 */
    private HealthApiKeyMapper keys = mock(HealthApiKeyMapper.class);
    /** 画面と共通の運動記録 */
    private WorkoutService workoutService = mock(WorkoutService.class);
    /** 運動 API の MVC */
    private MockMvc mvc;
    /** 実際の API 入出力仕様 */
    private JsonNode openApi;

    /**
     * 利用者1の外部キーに運動操作を許可する。
     *
     * @throws Exception
     *     契約や試験用の利用者を準備できなかった場合
     */
    @BeforeEach
    void setUp() throws Exception {
        try (var stream = new ClassPathResource("contracts/health-api/openapi.yaml").getInputStream()) {
            openApi = new YAMLMapper().readTree(stream);
        }
        var users = mock(DashboardUserService.class);
        when(users.findApiUsableById(1L)).thenReturn(Optional.of(new DashboardUserInfo()));
        when(keys.findWorkoutDigest(1L)).thenReturn(HexFormat.of().formatHex(HealthApiKeyDigest.of(KEY)));
        var access = instantiateClass(getResolvableConstructor(HealthApiAccessServiceImpl.class), users, keys);
        var service = instantiateClass(getResolvableConstructor(WorkoutApiServiceImpl.class), access, workoutService);
        mvc = MockMvcBuilders.standaloneSetup(new WorkoutApiController(service)).build();
    }

    /**
     * 本人の独自種目を登録し、選択肢として取得する。
     *
     * @throws Exception
     *     MVCの実行または契約の確認に失敗した場合
     */
    @Test
    void exerciseCatalog() throws Exception {
        String body = """
                {"category":"WALK","name":"公園","record_type":"STEPS"}
                """;
        when(workoutService.addExercise(1L, new ExerciseInputDefinition("WALK", "公園", null, "STEPS"))).thenReturn(11L);
        when(workoutService.exercises(1L)).thenReturn(List.of(
                new ExerciseDefinition(11L, "WALK", "ウォーキング", "公園", null, "STEPS")));
        mvc.perform(post(EXERCISES, 1).header("Api-Key", KEY).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(contract(EXERCISES))
                .andExpect(jsonPath("$.data").value(11));
        mvc.perform(get(EXERCISES, 1).header("Api-Key", KEY))
                .andExpect(status().isOk()).andExpect(contract(EXERCISES))
                .andExpect(jsonPath("$.data[0].exercise_id").value(11));
        verify(keys, times(2)).findWorkoutDigest(1L);
    }

    /**
     * 共通サービスに本人の ID と入力を渡し、実績を登録・検索・置換・削除する。
     *
     * @throws Exception
     *     MVCの実行または契約の確認に失敗した場合
     */
    @Test
    void workoutLifecycle() throws Exception {
        var date = LocalDate.of(2025, 12, 29);
        var input = new WorkoutInput(date, null, List.of(
                new ExerciseInput(11L, 15, null, 1500, null, null, null)));
        when(workoutService.register(1L, input)).thenReturn(3L);
        when(workoutService.history(1L, 11L, 0)).thenReturn(new WorkoutPage(List.of(
                new WorkoutSummary(3L, date, "公園", 15)), false));
        when(workoutService.detail(1L, 3L)).thenReturn(new WorkoutRecord(3L, input));
        mvc.perform(post(WORKOUTS, 1).header("Api-Key", KEY).contentType(MediaType.APPLICATION_JSON).content(INPUT))
                .andExpect(status().isOk()).andExpect(contract(WORKOUTS))
                .andExpect(jsonPath("$.data").value(3));
        mvc.perform(get(WORKOUTS, 1).header("Api-Key", KEY).param("exercise_id", "11"))
                .andExpect(status().isOk()).andExpect(contract(WORKOUTS))
                .andExpect(jsonPath("$.data.history[0].workout_id").value(3));
        mvc.perform(get(DETAIL, 1, 3).header("Api-Key", KEY))
                .andExpect(status().isOk()).andExpect(contract(DETAIL))
                .andExpect(jsonPath("$.data.workout.exercises[0].steps").value(1500));
        mvc.perform(put(DETAIL, 1, 3).header("Api-Key", KEY).contentType(MediaType.APPLICATION_JSON).content(INPUT))
                .andExpect(status().isOk()).andExpect(contract(DETAIL));
        mvc.perform(delete(DETAIL, 1, 3).header("Api-Key", KEY))
                .andExpect(status().isOk()).andExpect(contract(DETAIL));
        verify(workoutService).update(1L, 3L, input);
        verify(workoutService).delete(1L, 3L);
        verify(keys, times(5)).findWorkoutDigest(1L);
    }

    /**
     * 未許可・他人・未提示では実績にアクセスせず、登録用キーも消費しない。
     *
     * @throws Exception
     *     MVCの実行または契約の確認に失敗した場合
     */
    @Test
    void requiresWorkoutPermission() throws Exception {
        when(keys.findWorkoutDigest(1L)).thenReturn(null);
        when(keys.findExternalDigest(1L)).thenReturn(HexFormat.of().formatHex(HealthApiKeyDigest.of(KEY)));
        mvc.perform(post(WORKOUTS, 1).header("Api-Key", KEY).contentType(MediaType.APPLICATION_JSON).content(INPUT))
                .andExpect(status().isBadRequest()).andExpect(contract(WORKOUTS))
                .andExpect(jsonPath("$.error.code").value("CW0017"));
        mvc.perform(delete(DETAIL, 2, 3).header("Api-Key", KEY))
                .andExpect(status().isBadRequest()).andExpect(contract(DETAIL));
        mvc.perform(get(EXERCISES, 1)).andExpect(status().isBadRequest()).andExpect(contract(EXERCISES));
        verify(keys, never()).consumeRegistration(anyLong(), any());
        verifyNoInteractions(workoutService);
    }

    /**
     * 入力に含まれる所有者や小数の時間を受け付けず、対象なしも同じ応答にする。
     *
     * @throws Exception
     *     MVCの実行または契約の確認に失敗した場合
     */
    @Test
    void rejectsMalformedRequests() throws Exception {
        for (String body : List.of("null", INPUT + "{}", INPUT.replace("15,", "1.5,"),
                INPUT.replace("15,", "\"15\","), "{\"seq_user_id\":2}")) {
            mvc.perform(post(WORKOUTS, 1).header("Api-Key", KEY).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest()).andExpect(contract(WORKOUTS));
        }
        verifyNoInteractions(workoutService);
        when(workoutService.detail(1L, 9L)).thenThrow(new WorkoutException("対象なし"));
        mvc.perform(get(DETAIL, 1, 9).header("Api-Key", KEY))
                .andExpect(status().isBadRequest()).andExpect(contract(DETAIL))
                .andExpect(jsonPath("$.error.code").value("CW0017"));
    }

    /**
     * 正常なリクエスト本文と全レスポンスを操作ごとの契約と照合する。
     *
     * @param path
     *     OpenAPI上のパス
     * @return 契約を検証する処理
     */
    private ResultMatcher contract(String path) {
        return result -> {
            var request = result.getRequest();
            var response = result.getResponse();
            var operation = openApi.path("paths").path(path).path(request.getMethod().toLowerCase(java.util.Locale.ROOT));
            if (response.getStatus() == 200 && operation.has("requestBody")) {
                validateBody(operation.path("requestBody"),
                        new String(request.getContentAsByteArray(), StandardCharsets.UTF_8));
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
