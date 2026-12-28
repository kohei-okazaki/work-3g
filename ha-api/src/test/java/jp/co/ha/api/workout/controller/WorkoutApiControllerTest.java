package jp.co.ha.api.workout.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.beans.BeanUtils.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import jp.co.ha.api.ApiContract;
import jp.co.ha.api.workout.service.ExerciseListApiService;
import jp.co.ha.api.workout.service.ExerciseRegistApiService;
import jp.co.ha.api.workout.service.WorkoutDeleteApiService;
import jp.co.ha.api.workout.service.WorkoutListApiService;
import jp.co.ha.api.workout.service.WorkoutReferenceApiService;
import jp.co.ha.api.workout.service.WorkoutRegistApiService;
import jp.co.ha.api.workout.service.WorkoutUpdateApiService;
import jp.co.ha.business.exception.ApiErrorCode;
import jp.co.ha.business.healthinfo.service.HealthApiAccessService;
import jp.co.ha.business.healthinfo.service.HealthApiKeyDigest;
import jp.co.ha.business.user.service.DashboardUserService;
import jp.co.ha.business.workout.WorkoutException;
import jp.co.ha.business.workout.dto.ExerciseInput;
import jp.co.ha.business.workout.dto.ExerciseInputDefinition;
import jp.co.ha.business.workout.dto.WorkoutInput;
import jp.co.ha.business.workout.dto.WorkoutPage;
import jp.co.ha.business.workout.dto.WorkoutRecord;
import jp.co.ha.business.workout.service.WorkoutService;
import jp.co.ha.common.exception.ApiException;
import jp.co.ha.common.validator.BeanValidator;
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
    /** 入力や利用権限のどちらが原因でも同じ詳細を返す。 */
    private static final String ERROR = """
            {"result":"1","error":{"code":"CW0017","detail":"利用権限または運動の入力内容を確認してください。"}}
            """;
    /** 運動APIでも実際の入力制約を評価するためのファクトリー */
    private final ValidatorFactory validatorFactory = Validation.buildDefaultValidatorFactory();
    /** APIの利用者検索 */
    private final DashboardUserService dashboardUserService = mock(DashboardUserService.class);
    /** 本人の運動操作権限 */
    private HealthApiKeyMapper keys = mock(HealthApiKeyMapper.class);
    /** 画面と共通の運動記録 */
    private WorkoutService workoutService = mock(WorkoutService.class);
    /** 運動 API の MVC */
    private MockMvc mvc;
    /** 実際の API 入出力仕様 */
    private ApiContract contract;

    /**
     * 利用者1の外部キーに運動操作を許可する。
     *
     * @throws Exception
     *     契約や試験用の利用者を準備できなかった場合
     */
    @BeforeEach
    void setUp() throws Exception {
        contract = new ApiContract();
        when(dashboardUserService.findApiUsableById(1L)).thenReturn(Optional.of(new DashboardUserInfo()));
        when(keys.findWorkoutDigest(1L)).thenReturn(HexFormat.of().formatHex(HealthApiKeyDigest.of(KEY)));
        var access = instantiateClass(getResolvableConstructor(HealthApiAccessService.class), dashboardUserService, keys);
        var validator = new BeanValidator(validatorFactory.getValidator());
        mvc = MockMvcBuilders.standaloneSetup(
                new ExerciseListApiController(validator,
                        instantiateClass(getResolvableConstructor(ExerciseListApiService.class),
                                access, workoutService)),
                new ExerciseRegistApiController(validator,
                        instantiateClass(getResolvableConstructor(ExerciseRegistApiService.class),
                                access, workoutService)),
                new WorkoutRegistApiController(validator,
                        instantiateClass(getResolvableConstructor(WorkoutRegistApiService.class),
                                access, workoutService)),
                new WorkoutUpdateApiController(validator,
                        instantiateClass(getResolvableConstructor(WorkoutUpdateApiService.class),
                                access, workoutService)),
                new WorkoutDeleteApiController(validator,
                        instantiateClass(getResolvableConstructor(WorkoutDeleteApiService.class),
                                access, workoutService)),
                new WorkoutListApiController(validator,
                        instantiateClass(getResolvableConstructor(WorkoutListApiService.class),
                                access, workoutService)),
                new WorkoutReferenceApiController(validator,
                        instantiateClass(getResolvableConstructor(WorkoutReferenceApiService.class),
                                access, workoutService))).build();
    }

    /** テスト実行後にバリデーションのリソースを解放する。 */
    @AfterEach
    void closeValidatorFactory() {
        validatorFactory.close();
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
                .andExpect(status().isOk()).andExpect(contract.matches(EXERCISES))
                .andExpect(jsonPath("$.data").value(11));
        mvc.perform(get(EXERCISES, 1).header("Api-Key", KEY))
                .andExpect(status().isOk()).andExpect(contract.matches(EXERCISES))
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
                .andExpect(status().isOk()).andExpect(contract.matches(WORKOUTS))
                .andExpect(jsonPath("$.data").value(3));
        mvc.perform(get(WORKOUTS, 1).header("Api-Key", KEY).param("exercise_id", "11"))
                .andExpect(status().isOk()).andExpect(contract.matches(WORKOUTS))
                .andExpect(jsonPath("$.data.history[0].workout_id").value(3));
        mvc.perform(get(DETAIL, 1, 3).header("Api-Key", KEY))
                .andExpect(status().isOk()).andExpect(contract.matches(DETAIL))
                .andExpect(jsonPath("$.data.workout.exercises[0].steps").value(1500));
        mvc.perform(put(DETAIL, 1, 3).header("Api-Key", KEY).contentType(MediaType.APPLICATION_JSON).content(INPUT))
                .andExpect(status().isOk()).andExpect(contract.matches(DETAIL));
        mvc.perform(delete(DETAIL, 1, 3).header("Api-Key", KEY))
                .andExpect(status().isOk()).andExpect(contract.matches(DETAIL));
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
                .andExpect(status().isBadRequest()).andExpect(contract.matches(WORKOUTS))
                .andExpect(jsonPath("$.error.code").value("CW0017"));
        mvc.perform(delete(DETAIL, 2, 3).header("Api-Key", KEY))
                .andExpect(status().isBadRequest()).andExpect(contract.matches(DETAIL));
        mvc.perform(get(EXERCISES, 1)).andExpect(status().isBadRequest()).andExpect(contract.matches(EXERCISES))
                .andExpect(content().json(ERROR, JsonCompareMode.STRICT));
        verify(keys, never()).consumeRegistration(anyLong(), any());
        verifyNoInteractions(workoutService);
    }

    /**
     * 全操作で長さ不足のキーを利用者検索前に拒否し、キーや内部の検証理由を応答に含めない。
     *
     * @throws Exception
     *     MVCの実行または応答の検証に失敗した場合
     */
    @Test
    void validatesKeyBeforeLookupForEveryOperation() throws Exception {
        for (var request : List.of(get(EXERCISES, 1), post(EXERCISES, 1).content("{}"),
                post(WORKOUTS, 1).content(INPUT), put(DETAIL, 1, 3).content(INPUT),
                delete(DETAIL, 1, 3), get(WORKOUTS, 1), get(DETAIL, 1, 3))) {
            mvc.perform(request.header("Api-Key", KEY.substring(1)).contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().json(ERROR, JsonCompareMode.STRICT));
        }
        verifyNoInteractions(dashboardUserService, keys, workoutService);
    }

    /**
     * 形式が正しい別のキーでは、本文が壊れていてもJSONの変換より先に利用判定で拒否する。
     *
     * @throws Exception
     *     MVCの実行または拒否理由の検証に失敗した場合
     */
    @Test
    void checksAccessBeforeReadingBodies() throws Exception {
        for (var request : List.of(post(EXERCISES, 1), post(WORKOUTS, 1), put(DETAIL, 1, 3))) {
            var result = mvc.perform(request.header("Api-Key", "b".repeat(64))
                    .contentType(MediaType.APPLICATION_JSON).content("{"))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().json(ERROR, JsonCompareMode.STRICT))
                    .andReturn();
            var failure = assertInstanceOf(ApiException.class, result.getResolvedException());
            assertEquals(ApiErrorCode.API_EXEC_ERROR, failure.getErrorCode());
        }
        verify(keys, times(3)).findWorkoutDigest(1L);
        verifyNoInteractions(workoutService);
    }

    /**
     * 必須の本文がない場合は利用判定や更新を行わない。
     *
     * @throws Exception
     *     MVCの実行または応答の検証に失敗した場合
     */
    @Test
    void requiresRequestBody() throws Exception {
        mvc.perform(post(WORKOUTS, 1).header("Api-Key", KEY).contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest()).andExpect(contract.matches(WORKOUTS))
                .andExpect(content().json(ERROR, JsonCompareMode.STRICT));
        verifyNoInteractions(dashboardUserService, keys, workoutService);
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
                    .andExpect(status().isBadRequest()).andExpect(contract.matches(WORKOUTS))
                    .andExpect(content().json(ERROR, JsonCompareMode.STRICT));
        }
        verifyNoInteractions(workoutService);
        when(workoutService.detail(1L, 9L)).thenThrow(new WorkoutException("対象なし"));
        mvc.perform(get(DETAIL, 1, 9).header("Api-Key", KEY))
                .andExpect(status().isBadRequest()).andExpect(contract.matches(DETAIL))
                .andExpect(jsonPath("$.error.code").value("CW0017"));
    }
}
