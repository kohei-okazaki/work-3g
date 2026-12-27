package jp.co.ha.api.food.controller;

import static org.mockito.Mockito.*;
import static org.springframework.beans.BeanUtils.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import jp.co.ha.api.ApiContract;
import jp.co.ha.api.exception.RestApiExceptionHandler;
import jp.co.ha.api.food.service.FoodApiSupport;
import jp.co.ha.api.food.service.NutritionGoalReferenceApiService;
import jp.co.ha.api.food.service.NutritionGoalUpdateApiService;
import jp.co.ha.api.food.service.NutritionSummaryApiService;
import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.service.NutritionService;
import jp.co.ha.business.healthinfo.service.HealthApiAccessService;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.db.dto.DailyMealCount;
import jp.co.ha.db.dto.DailyNutrientSum;
import jp.co.ha.db.dto.DashboardUserRecoveryInfo;
import jp.co.ha.db.dto.FoodVersionInfo;
import jp.co.ha.db.entity.NutritionGoal;
import jp.co.ha.db.mapper.DashboardUserInfoMapper;
import jp.co.ha.db.mapper.FoodVersionMapper;
import jp.co.ha.db.mapper.MealDetailMapper;
import jp.co.ha.db.mapper.MealNutritionMapper;
import jp.co.ha.db.mapper.NutritionGoalMapper;

/**
 * 栄養情報の3操作を共通業務まで通し、所有者と公開項目をOpenAPIと照合する。
 *
 * @version 1.0.0
 */
public class NutritionApiControllerTest {

    /** 一般APIの入力制約を実際に評価するためのファクトリー */
    private final ValidatorFactory validatorFactory = Validation.buildDefaultValidatorFactory();

    /** 集計の入口 */
    private static final String SUMMARY = "/api/{seq_user_id}/nutrition/summary";
    /** 目標の入口 */
    private static final String GOALS = "/api/{seq_user_id}/nutrition/goals";
    /** 架空のキー */
    private static final String KEY = "1a".repeat(32);
    /** 架空の記録日 */
    private static final LocalDate DAY = LocalDate.of(2024, 2, 29);
    /** 解除する項目も明示した要求 */
    private static final String INPUT = """
            {"energy_kcal":2000,"protein_g":50.1,"fat_g":null,"carbohydrate_g":210}
            """;
    /** 利用判定 */
    private final HealthApiAccessService accessService = mock(HealthApiAccessService.class);
    /** 本人の確認 */
    private final DashboardUserInfoMapper users = mock(DashboardUserInfoMapper.class);
    /** 目標履歴 */
    private final NutritionGoalMapper goals = mock(NutritionGoalMapper.class);
    /** 版と明細数 */
    private final MealDetailMapper items = mock(MealDetailMapper.class);
    /** 確定済みの小計 */
    private final MealNutritionMapper values = mock(MealNutritionMapper.class);
    /** 出典 */
    private final FoodVersionMapper versions = mock(FoodVersionMapper.class);
    /** 障害通知 */
    private final SlackApiComponent slack = mock(SlackApiComponent.class);
    /** 入出力の契約 */
    private ApiContract contract;
    /** HTTP操作 */
    private MockMvc mvc;

    /**
     * 実際の認可順序、入力変換、計算処理、エラー応答を組み合わせる。
     *
     * @throws Exception
     *     契約を読み込めない場合
     */
    @BeforeEach
    void setUp() throws Exception {
        contract = new ApiContract();
        var food = new FoodApiSupport(accessService);
        var service = instantiateClass(getResolvableConstructor(NutritionService.class),
                users, goals, items, values, versions);
        var messages = new ResourceBundleMessageSource();
        messages.setBasename("commonErrorCode");
        var common = new RestApiExceptionHandler(messages, slack);
        var validator = new BeanValidator(validatorFactory.getValidator());
        mvc = MockMvcBuilders.standaloneSetup(
                new NutritionSummaryApiController(validator,
                        instantiateClass(getResolvableConstructor(NutritionSummaryApiService.class),
                                food, service)),
                new NutritionGoalReferenceApiController(validator,
                        instantiateClass(getResolvableConstructor(NutritionGoalReferenceApiService.class),
                                food, service)),
                new NutritionGoalUpdateApiController(validator,
                        instantiateClass(getResolvableConstructor(NutritionGoalUpdateApiService.class),
                                food, service)))
                .setControllerAdvice(new MealApiExceptionHandler(common), common).build();
        when(users.findCurrentVersion(7L)).thenReturn(1L);
        when(users.lockActiveDashboardUser(7L)).thenReturn(new DashboardUserRecoveryInfo(7, null, 1));
    }

    /** 検証で使用したリソースを解放する。 */
    @AfterEach
    void closeValidatorFactory() {
        validatorFactory.close();
    }

    /**
     * うるう月の欠測日、摂取量と目標の比較、版の開示範囲を検証する。
     *
     * @throws Exception
     *     要求処理の失敗
     */
    @Test
    void returnsSummaryFromSavedAmounts() throws Exception {
        var from = DAY.withDayOfMonth(1);
        when(items.countByDateAndVersion(7, from, DAY)).thenReturn(List.of(new DailyMealCount(DAY, 5, 1)));
        when(values.sumByDateAndStatus(7, from, DAY)).thenReturn(List.of(
                new DailyNutrientSum(DAY, "ENERC_KCAL", "熱量", "kcal", 0, "VALUE", 1, BigDecimal.valueOf(1500))));
        when(goals.findEffective(7, from, DAY)).thenReturn(List.of(
                new NutritionGoal(7, DAY, BigDecimal.valueOf(2000), null, null, null)));
        when(versions.findReleased(5L)).thenReturn(new FoodVersionInfo(5L, 1L, "試験版", "2024-01", DAY, null, 1,
                "試験", "https://example.invalid", "test", null, 1L, "ARCHIVED", DAY.atStartOfDay()));
        mvc.perform(get(SUMMARY, 7).header("Api-Key", KEY).param("period", "MONTH").param("date", DAY.toString()))
                .andExpect(status().isOk()).andExpect(contract.matches(SUMMARY))
                .andExpect(jsonPath("$.data.from").value("2024-02-01"))
                .andExpect(jsonPath("$.data.to").value("2024-02-29"))
                .andExpect(jsonPath("$.data.recorded_days").value(1))
                .andExpect(jsonPath("$.data.calendar_days").value(29))
                .andExpect(jsonPath("$.data.totals[0].difference").value(-500))
                .andExpect(jsonPath("$.data.totals[0].achievement_rate").value(75.0))
                .andExpect(jsonPath("$.data.days[0].totals[0].status").value("NO_RECORD"))
                .andExpect(jsonPath("$.data.days[28].totals[0].total").value(1500))
                .andExpect(jsonPath("$.data.pfc.reason").value("INCOMPLETE"))
                .andExpect(jsonPath("$.data.sources[0].calculated").value(true))
                .andExpect(jsonPath("$.data.sources[0].import_id").doesNotExist());
        verify(accessService).checkNutritionUse(7L, KEY);
    }

    /**
     * 目標未設定、過去日の取得、部分設定と全解除を検証する。
     *
     * @throws Exception
     *     要求処理の失敗
     */
    @Test
    void readsSetsAndClearsGoals() throws Exception {
        mvc.perform(get(GOALS, 7).header("Api-Key", KEY))
                .andExpect(status().isOk()).andExpect(contract.matches(GOALS))
                .andExpect(jsonPath("$.data.effective_from").value(org.hamcrest.Matchers.nullValue()));
        when(goals.findEffective(7, DAY, DAY)).thenReturn(List.of(
                new NutritionGoal(7, DAY, BigDecimal.TEN, null, null, null)));
        mvc.perform(get(GOALS, 7).header("Api-Key", KEY).param("date", DAY.toString()))
                .andExpect(status().isOk()).andExpect(contract.matches(GOALS))
                .andExpect(jsonPath("$.data.goals.energy_kcal").value(10));
        mvc.perform(put(GOALS, 7).header("Api-Key", KEY).contentType(MediaType.APPLICATION_JSON).content(INPUT))
                .andExpect(status().isOk()).andExpect(contract.matches(GOALS))
                .andExpect(jsonPath("$.data.goals.protein_g").value(50.1));
        mvc.perform(put(GOALS, 7).header("Api-Key", KEY).contentType(MediaType.APPLICATION_JSON)
                .content(INPUT.replace("2000", "null").replace("50.1", "null").replace("210", "null")))
                .andExpect(status().isOk()).andExpect(contract.matches(GOALS))
                .andExpect(jsonPath("$.data.goals.energy_kcal").value(org.hamcrest.Matchers.nullValue()));
        verify(goals, times(2)).save(argThat(row -> row.seqUserId() == 7));
        verify(accessService, times(4)).checkNutritionUse(7L, KEY);
    }

    /**
     * 別人のキー、認証情報なし、パス不正は業務処理に渡さない。
     *
     * @throws Exception
     *     要求処理の失敗
     */
    @Test
    void rejectsOtherOwnersBeforeProcessing() throws Exception {
        mvc.perform(get(GOALS, 7)).andExpect(status().isBadRequest()).andExpect(contract.matches(GOALS));
        mvc.perform(get(SUMMARY, "bad").header("Api-Key", KEY)).andExpect(status().isBadRequest());
        verifyNoInteractions(accessService);
        doThrow(new FoodSelectionException(FoodSelectionException.Reason.INVALID))
                .when(accessService).checkNutritionUse(8L, KEY);
        for (var request : List.of(get(GOALS, 8), put(GOALS, 8).contentType(MediaType.APPLICATION_JSON).content(INPUT),
                get(SUMMARY, 8).param("period", "DAY").param("date", DAY.toString()))) {
            mvc.perform(request.header("Api-Key", KEY)).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("CW0017"));
        }
        verify(accessService, times(3)).checkNutritionUse(8L, KEY);
        verifyNoInteractions(users, goals, items, values, versions, slack);
    }

    /**
     * 項目の省略・重複、単位や桁の違反、期間外や余分な要求では書き込まない。
     *
     * @throws Exception
     *     要求処理の失敗
     */
    @Test
    void rejectsInvalidInputs() throws Exception {
        for (var request : List.of(get(SUMMARY, 7), get(SUMMARY, 7).param("period", "day"),
                get(SUMMARY, 7).param("period", "DAY"), get(SUMMARY, 7).param("period", "DAY", "MONTH"),
                get(SUMMARY, 7).param("period", "DAY").param("date", "2023-02-29"), get(SUMMARY, 7).content("{}"),
                get(GOALS, 7).param("date", ""), get(GOALS, 7).param("date", "9999-01-01"),
                get(GOALS, 7).param("date", "1000-12-31"), get(GOALS, 7).content("{}"),
                put(GOALS, 7).param("date", DAY.toString()).content(INPUT), put(GOALS, 7).content(INPUT))) {
            mvc.perform(request.header("Api-Key", KEY)).andExpect(status().isBadRequest());
        }
        for (var body : List.of("{}", INPUT + "{}", INPUT.replace("fat_g", "fat_mg"),
                INPUT.replace("2000", "0"), INPUT.replace("2000", "100000"), INPUT.replace("2000", "20.1"),
                INPUT.replace("50.1", "50.11"), INPUT.replace("50.1", "10000"), INPUT.replace("210", "-1"),
                INPUT.replace("210", "\"210\""), INPUT.replace("null", "false"),
                INPUT.replace("{", "{\"seq_user_id\":7,"), INPUT.replace("{", "{\"energy_kcal\":1,"))) {
            mvc.perform(put(GOALS, 7).header("Api-Key", KEY).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest()).andExpect(contract.matches(GOALS));
        }
        verifyNoInteractions(goals, items, values, versions, slack);
    }

    /**
     * 更新失敗時に入力や原因例外を通知しない。
     *
     * @throws Exception
     *     要求処理の失敗
     */
    @Test
    void sanitizesStorageErrors() throws Exception {
        doThrow(new DataIntegrityViolationException("private")).when(goals).save(any());
        mvc.perform(put(GOALS, 7).header("Api-Key", KEY).contentType(MediaType.APPLICATION_JSON).content(INPUT))
                .andExpect(status().isBadRequest()).andExpect(contract.matches(GOALS))
                .andExpect(jsonPath("$.error.code").value("CE0002"));
        verify(slack).sendError(eq(SlackApiComponent.ContentType.API), argThat(error -> error.getCause() == null
                && error.getMessage().equals(DataIntegrityViolationException.class.getName())));
    }
}
