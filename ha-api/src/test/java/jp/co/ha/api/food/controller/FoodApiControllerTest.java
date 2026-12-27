package jp.co.ha.api.food.controller;

import static org.mockito.Mockito.*;
import static org.springframework.beans.BeanUtils.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.math.BigDecimal;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import jp.co.ha.api.ApiContract;
import jp.co.ha.api.food.service.FoodApiSupport;
import jp.co.ha.api.food.service.FoodCalculationApiService;
import jp.co.ha.api.food.service.FoodCategoryListApiService;
import jp.co.ha.api.food.service.FoodReferenceApiService;
import jp.co.ha.api.food.service.FoodSearchApiService;
import jp.co.ha.api.food.service.NutrientListApiService;
import jp.co.ha.business.food.service.FoodReferenceService;
import jp.co.ha.business.healthinfo.service.HealthApiAccessService;
import jp.co.ha.business.healthinfo.service.HealthApiKeyDigest;
import jp.co.ha.business.user.service.DashboardUserService;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.db.dto.FoodNutrient;
import jp.co.ha.db.dto.FoodVersionInfo;
import jp.co.ha.db.entity.DashboardUserInfo;
import jp.co.ha.db.entity.FoodCategoryMt;
import jp.co.ha.db.entity.FoodMt;
import jp.co.ha.db.entity.NutrientMt;
import jp.co.ha.db.mapper.FoodCategoryMtMapper;
import jp.co.ha.db.mapper.FoodMtMapper;
import jp.co.ha.db.mapper.FoodNutritionMtMapper;
import jp.co.ha.db.mapper.FoodVersionMapper;
import jp.co.ha.db.mapper.HealthApiKeyMapper;
import jp.co.ha.db.mapper.NutrientMtMapper;

/**
 * 食品5操作の認証順、業務処理と契約を実際のMVC応答で確認する。
 *
 * @version 1.0.0
 */
public class FoodApiControllerTest {

    /** 一般APIの入力制約を実際に評価するためのファクトリー */
    private final ValidatorFactory validatorFactory = Validation.buildDefaultValidatorFactory();

    /** 食品検索 */
    private static final String FOODS = "/api/{seq_user_id}/foods";
    /** 分類一覧 */
    private static final String CATEGORIES = "/api/{seq_user_id}/food-categories";
    /** 栄養素一覧 */
    private static final String NUTRIENTS = "/api/{seq_user_id}/nutrients";
    /** 食品詳細 */
    private static final String DETAIL = FOODS + "/{food_no}";
    /** 重量換算 */
    private static final String CALCULATE = DETAIL + "/calculate";
    /** テスト専用の外部キー */
    private static final String KEY = "a5".repeat(32);
    /** 試験用の換算要求 */
    private static final String INPUT = "{\"version_id\":72,\"weight_g\":150}";
    /** 発行済み権限 */
    private final HealthApiKeyMapper keys = mock(HealthApiKeyMapper.class);
    /** 公開先 */
    private final FoodVersionMapper versions = mock(FoodVersionMapper.class);
    /** 食品操作の契約 */
    private ApiContract contract;
    /** 実際のコントローラー */
    private MockMvc mvc;

    /**
     * 利用者1に栄養操作を許可し、画面と同じ基準値を準備する。
     *
     * @throws Exception
     *     契約を取得できない場合
     */
    @BeforeEach
    void setUp() throws Exception {
        contract = new ApiContract();
        var users = mock(DashboardUserService.class);
        when(users.findApiUsableById(1L)).thenReturn(Optional.of(new DashboardUserInfo()));
        when(keys.findNutritionDigest(1L)).thenReturn(HexFormat.of().formatHex(HealthApiKeyDigest.of(KEY)));
        var access = instantiateClass(getResolvableConstructor(HealthApiAccessService.class), users, keys);
        var foods = mock(FoodMtMapper.class);
        var amounts = mock(FoodNutritionMtMapper.class);
        var groups = mock(FoodCategoryMtMapper.class);
        var nutrients = mock(NutrientMtMapper.class);
        var day = LocalDate.of(2025, 1, 1);
        when(versions.findReleased(null)).thenReturn(new FoodVersionInfo(72L, 71L, "試験版", "2025-01",
                day, null, 1, "試験用成分表", "https://example.test/foods", "test", null, 1L,
                "PUBLISHED", day.atStartOfDay()));
        var food = new FoodMt(72L, "01001", "01", "0001", "試験ごはん", "試験ごはん", "炊き",
                BigDecimal.valueOf(100), 0, null);
        var values = List.of(
                new FoodNutrient("01001", "ENERC_KCAL", "エネルギー", "kcal", 0, 1,
                        BigDecimal.valueOf(150), "150", "VALUE", null, false),
                new FoodNutrient("01001", "FAT-", "脂質", "g", 1, 2, null, "Tr", "TRACE", null, false),
                new FoodNutrient("01001", "FIB-", "食物繊維", "g", 1, 3, null, "-", "UNMEASURED", null, false));
        when(groups.findByVersion(72L)).thenReturn(List.of(new FoodCategoryMt(72L, "01", "試験食品群")));
        when(foods.search(72L, "ごはん", "01", 0L, 21)).thenReturn(List.of(food));
        when(foods.findReleased(72L, "01001")).thenReturn(food);
        when(amounts.findSummary(eq(72L), eq(List.of("01001")), anyList())).thenReturn(values);
        when(amounts.findReleased(72L, "01001")).thenReturn(values);
        when(nutrients.findByVersion(72L)).thenReturn(List.of(new NutrientMt(72L, "PROT-", "たんぱく質", "g", 1, 1)));
        var reference = instantiateClass(getResolvableConstructor(FoodReferenceService.class),
                versions, foods, amounts, groups, nutrients);
        var support = new FoodApiSupport(access);
        var validator = new BeanValidator(validatorFactory.getValidator());
        mvc = MockMvcBuilders.standaloneSetup(
                new FoodCategoryListApiController(validator,
                        instantiateClass(getResolvableConstructor(FoodCategoryListApiService.class),
                                support, reference)),
                new FoodSearchApiController(validator,
                        instantiateClass(getResolvableConstructor(FoodSearchApiService.class),
                                support, reference)),
                new FoodReferenceApiController(validator,
                        instantiateClass(getResolvableConstructor(FoodReferenceApiService.class),
                                support, reference)),
                new NutrientListApiController(validator,
                        instantiateClass(getResolvableConstructor(NutrientListApiService.class),
                                support, reference)),
                new FoodCalculationApiController(validator,
                        instantiateClass(getResolvableConstructor(FoodCalculationApiService.class),
                                support, reference))).build();
    }

    /** 検証で使用したリソースを解放する。 */
    @AfterEach
    void closeValidatorFactory() {
        validatorFactory.close();
    }

    /**
     * 分類から検索、詳細、成分定義、換算まで同じ版と単位で取得する。
     *
     * @throws Exception
     *     MVCの処理、契約の検証に失敗した場合
     */
    @Test
    void readsCatalogAndConvertsEdibleWeight() throws Exception {
        mvc.perform(get(CATEGORIES, 1).header("Api-Key", KEY))
                .andExpect(status().isOk()).andExpect(contract.matches(CATEGORIES))
                .andExpect(jsonPath("$.data.categories[0].category_code").value("01"))
                .andExpect(jsonPath("$.data.source.version_id").value(72));
        mvc.perform(get(FOODS, 1).header("Api-Key", KEY).param("category_code", "01")
                .param("name", "  ごはん  ").param("page", "0").param("version_id", "72"))
                .andExpect(status().isOk()).andExpect(contract.matches(FOODS))
                .andExpect(jsonPath("$.data.items[0].food.food_no").value("01001"))
                .andExpect(jsonPath("$.data.items[0].food.cooking_state").value("炊き"))
                .andExpect(jsonPath("$.data.items[0].nutrients[0].value").value(150));
        mvc.perform(get(FOODS, 1).header("Api-Key", KEY))
                .andExpect(status().isOk()).andExpect(contract.matches(FOODS))
                .andExpect(jsonPath("$.data.items").isEmpty()).andExpect(jsonPath("$.data.has_next").value(false));
        mvc.perform(get(DETAIL, 1, "01001").header("Api-Key", KEY).param("version_id", "72"))
                .andExpect(status().isOk()).andExpect(contract.matches(DETAIL))
                .andExpect(jsonPath("$.data.nutrients[0].unit").value("kcal"));
        mvc.perform(get(NUTRIENTS, 1).header("Api-Key", KEY))
                .andExpect(status().isOk()).andExpect(contract.matches(NUTRIENTS))
                .andExpect(jsonPath("$.data.nutrients[0].code").value("PROT-"));
        mvc.perform(post(CALCULATE, 1, "01001").header("Api-Key", KEY)
                .contentType("application/json;charset=UTF-8").content(INPUT))
                .andExpect(status().isOk()).andExpect(contract.matches(CALCULATE))
                .andExpect(jsonPath("$.data.source.calculated").value(true))
                .andExpect(jsonPath("$.data.base_nutrients[0].value").value(150))
                .andExpect(jsonPath("$.data.nutrients[0].value").value(225))
                .andExpect(jsonPath("$.data.nutrients[1].value").isEmpty())
                .andExpect(jsonPath("$.data.nutrients[1].status").value("TRACE"))
                .andExpect(jsonPath("$.data.nutrients[2].status").value("UNMEASURED"));
    }

    /**
     * 認証前にマスタの状態や入力エラーを知らせず、一時キーを消費しない。
     *
     * @throws Exception
     *     MVCの処理に失敗した場合
     */
    @Test
    void authorizesBeforeReadingInputOrPublication() throws Exception {
        mvc.perform(get(FOODS, 1)).andExpect(status().isBadRequest()).andExpect(contract.matches(FOODS));
        mvc.perform(get(FOODS, "x").header("Api-Key", KEY)).andExpect(status().isBadRequest());
        mvc.perform(get(FOODS, 0).header("Api-Key", KEY)).andExpect(status().isBadRequest());
        mvc.perform(get(CATEGORIES, 2).header("Api-Key", KEY))
                .andExpect(status().isBadRequest()).andExpect(contract.matches(CATEGORIES));
        verifyNoInteractions(keys);
        when(keys.findNutritionDigest(1L)).thenReturn(null);
        mvc.perform(post(CALCULATE, 1, "01001").header("Api-Key", KEY)
                .contentType(MediaType.APPLICATION_JSON).content("invalid"))
                .andExpect(status().isBadRequest()).andExpect(contract.matches(CALCULATE))
                .andExpect(jsonPath("$.error.reason").doesNotExist());
        verify(keys).findNutritionDigest(1L);
        verify(keys, never()).consumeRegistration(anyLong(), any());
        verifyNoInteractions(versions);
    }

    /**
     * 未公開と版変更を区別し、旧版にフォールバックしない。
     *
     * @throws Exception
     *     MVCの処理に失敗した場合
     */
    @Test
    void reportsPublicationAfterAuthentication() throws Exception {
        mvc.perform(get(DETAIL, 1, "01001").header("Api-Key", KEY).param("version_id", "71"))
                .andExpect(status().isBadRequest()).andExpect(contract.matches(DETAIL))
                .andExpect(jsonPath("$.error.reason").value("VERSION_CHANGED"));
        when(versions.findReleased(null)).thenReturn(null);
        mvc.perform(get(NUTRIENTS, 1).header("Api-Key", KEY))
                .andExpect(status().isBadRequest()).andExpect(contract.matches(NUTRIENTS))
                .andExpect(jsonPath("$.error.reason").value("NOT_PUBLISHED"));
    }

    /**
     * 未定義や重複の項目、版なしの継続検索、桁違いと廃止食品を拒否する。
     *
     * @throws Exception
     *     MVCの処理に失敗した場合
     */
    @Test
    void rejectsInvalidSelections() throws Exception {
        for (String page : List.of("", "1", "-1", "2147483648")) {
            mvc.perform(get(FOODS, 1).header("Api-Key", KEY).param("page", page))
                    .andExpect(status().isBadRequest()).andExpect(contract.matches(FOODS));
        }
        mvc.perform(get(NUTRIENTS, 1).header("Api-Key", KEY).param("version_id", ""))
                .andExpect(status().isBadRequest()).andExpect(contract.matches(NUTRIENTS));
        mvc.perform(get(FOODS, 1).header("Api-Key", KEY).param("name", "a", "b"))
                .andExpect(status().isBadRequest()).andExpect(contract.matches(FOODS));
        mvc.perform(get(CATEGORIES, 1).header("Api-Key", KEY).param("seq_user_id", "1"))
                .andExpect(status().isBadRequest()).andExpect(contract.matches(CATEGORIES));
        mvc.perform(get(DETAIL, 1, "01001").header("Api-Key", KEY)).andExpect(status().isBadRequest());
        for (String foodNo : List.of("1001", "01999")) {
            mvc.perform(get(DETAIL, 1, foodNo).header("Api-Key", KEY).param("version_id", "72"))
                    .andExpect(status().isBadRequest()).andExpect(contract.matches(DETAIL))
                    .andExpect(jsonPath("$.error.reason").doesNotExist());
        }
    }

    /**
     * JSONの数値を文字列から補わず、入力重量の境界と余分な項目を検査する。
     *
     * @throws Exception
     *     MVCの処理に失敗した場合
     */
    @Test
    void rejectsInvalidWeightsAndUnexpectedFields() throws Exception {
        mvc.perform(post(CALCULATE, 1, "01001").header("Api-Key", KEY).content(INPUT))
                .andExpect(status().isBadRequest()).andExpect(contract.matches(CALCULATE));
        mvc.perform(post(CALCULATE, 1, "01001").header("Api-Key", KEY).contentType(MediaType.TEXT_PLAIN).content(INPUT))
                .andExpect(status().isBadRequest()).andExpect(contract.matches(CALCULATE));
        for (String value : List.of("", "null", "{}", INPUT + "{}", INPUT.replace("72", "72.5"),
                INPUT.replace("72", "\"72\""), INPUT.replace("150", "\"150\""),
                INPUT.replace("150", "0"), INPUT.replace("150", "-1"), INPUT.replace("150", "10000"),
                INPUT.replace("150", "1.01"), INPUT.replace("150", "150,\"weight_g\":5"),
                INPUT.replace("150", "150,\"seq_user_id\":2"))) {
            mvc.perform(post(CALCULATE, 1, "01001").header("Api-Key", KEY)
                    .contentType(MediaType.APPLICATION_JSON).content(value))
                    .andExpect(status().isBadRequest()).andExpect(contract.matches(CALCULATE));
        }
    }
}
