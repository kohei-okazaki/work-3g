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
import jp.co.ha.api.food.service.FavoriteFoodDeleteApiService;
import jp.co.ha.api.food.service.FavoriteFoodListApiService;
import jp.co.ha.api.food.service.FavoriteFoodRegistApiService;
import jp.co.ha.api.food.service.FoodApiSupport;
import jp.co.ha.api.food.service.MealDeleteApiService;
import jp.co.ha.api.food.service.MealListApiService;
import jp.co.ha.api.food.service.MealReferenceApiService;
import jp.co.ha.api.food.service.MealRegistApiService;
import jp.co.ha.api.food.service.MealRequestParser;
import jp.co.ha.api.food.service.MealReuseApiService;
import jp.co.ha.api.food.service.MealUpdateApiService;
import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.dto.FoodCatalog.Food;
import jp.co.ha.business.food.dto.FoodCatalog.Nutrient;
import jp.co.ha.business.food.dto.MealRecord;
import jp.co.ha.business.food.dto.MealRecord.Candidate;
import jp.co.ha.business.food.dto.MealRecord.Favorite;
import jp.co.ha.business.food.dto.MealRecord.Input;
import jp.co.ha.business.food.dto.MealRecord.Selection;
import jp.co.ha.business.food.service.MealService;
import jp.co.ha.business.healthinfo.service.HealthApiAccessService;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.db.dto.FoodCitation;

/**
 * 本人と入力の照合順および食事関連9操作のOpenAPI契約を確認する。
 *
 * @version 1.0.0
 */
public class MealApiControllerTest {

    /** 一般APIの入力制約を実際に評価するためのファクトリー */
    private final ValidatorFactory validatorFactory = Validation.buildDefaultValidatorFactory();

    /** 食事の入口 */
    private static final String MEALS = "/api/{seq_user_id}/meals";
    /** 食事の識別子付きの入口 */
    private static final String MEAL = MEALS + "/{meal_id}";
    /** 再利用の入口 */
    private static final String REUSE = MEAL + "/reuse";
    /** よく利用する食品の一覧 */
    private static final String FAVORITES = "/api/{seq_user_id}/favorite-foods";
    /** 食品の登録・解除 */
    private static final String FAVORITE = FAVORITES + "/{food_no}";
    /** テスト用のヘッダー */
    private static final String KEY = "1a".repeat(32);
    /** 架空の食事日 */
    private static final LocalDate DAY = LocalDate.of(2024, 1, 1);
    /** 食事日と区分 */
    private static final String HEADER = "\"date\":\"2024-01-01\",\"meal_type\":\"LUNCH\"";
    /** 選択した食品 */
    private static final String HASH = "a".repeat(64);
    /** 食品と摂取量 */
    private static final String FOOD = "\"food_no\":\"01001\",\"weight_g\":150.1";
    /** 新規選択 */
    private static final String ITEM = FOOD + ",\"selection_hash\":\"" + HASH + "\"";
    /** 新規登録 */
    private static final String INPUT = "{" + HEADER + ",\"items\":[{" + ITEM + "}]}";

    /** 認可の呼び出し確認 */
    private final HealthApiAccessService accessService = mock(HealthApiAccessService.class);
    /** 所有者と明細の引き渡し確認 */
    private final MealService mealService = mock(MealService.class);
    /** 障害通知先。 */
    private final SlackApiComponent slack = mock(SlackApiComponent.class);
    /** 一般APIの契約 */
    private ApiContract contract;
    /** HTTP入出力 */
    private MockMvc mvc;

    /**
     * 実際の要求変換とシリアライズを使う。
     *
     * @throws Exception
     *     検証中に例外が発生した場合
     */
    @BeforeEach
    void setUp() throws Exception {
        contract = new ApiContract();
        var food = new FoodApiSupport(accessService);
        var parser = new MealRequestParser(food);
        var messages = new ResourceBundleMessageSource();
        messages.setBasename("commonErrorCode");
        var common = new RestApiExceptionHandler(messages, slack);
        var validator = new BeanValidator(validatorFactory.getValidator());
        mvc = MockMvcBuilders.standaloneSetup(
                new MealListApiController(validator,
                        instantiateClass(getResolvableConstructor(MealListApiService.class),
                                food, parser, mealService)),
                new MealRegistApiController(validator,
                        instantiateClass(getResolvableConstructor(MealRegistApiService.class),
                                food, parser, mealService)),
                new MealReferenceApiController(validator,
                        instantiateClass(getResolvableConstructor(MealReferenceApiService.class),
                                food, parser, mealService)),
                new MealUpdateApiController(validator,
                        instantiateClass(getResolvableConstructor(MealUpdateApiService.class),
                                food, parser, mealService)),
                new MealDeleteApiController(validator,
                        instantiateClass(getResolvableConstructor(MealDeleteApiService.class),
                                food, parser, mealService)),
                new MealReuseApiController(validator,
                        instantiateClass(getResolvableConstructor(MealReuseApiService.class),
                                food, parser, mealService)),
                new FavoriteFoodListApiController(validator,
                        instantiateClass(getResolvableConstructor(FavoriteFoodListApiService.class),
                                food, parser, mealService)),
                new FavoriteFoodRegistApiController(validator,
                        instantiateClass(getResolvableConstructor(FavoriteFoodRegistApiService.class),
                                food, parser, mealService)),
                new FavoriteFoodDeleteApiController(validator,
                        instantiateClass(getResolvableConstructor(FavoriteFoodDeleteApiService.class),
                                food, parser, mealService)))
                .setControllerAdvice(new MealApiExceptionHandler(common), common).build();
    }

    /** 検証で使用したリソースを解放する。 */
    @AfterEach
    void closeValidatorFactory() {
        validatorFactory.close();
    }

    /**
     * 保存障害の通知と応答に例外本文や原因例外を含めない。
     *
     * @throws Exception
     *     要求の実行に失敗した場合
     */
    @Test
    void omitsFailureDetails() throws Exception {
        var failure = new DataIntegrityViolationException("internal-value", new Exception("internal-cause"));
        when(mealService.create(eq(7L), any())).thenThrow(failure);
        mvc.perform(post(MEALS, 7).header("Api-Key", KEY).contentType(MediaType.APPLICATION_JSON).content(INPUT))
                .andExpect(status().isBadRequest()).andExpect(contract.matches(MEALS))
                .andExpect(jsonPath("$.error.code").value("CE0002"))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("internal"))));
        verify(slack).send(eq(ContentType.API), argThat((String text) -> !text.contains("internal")));
        verify(slack).sendError(eq(ContentType.API), argThat(error -> error.getCause() == null
                && error.getMessage().equals(DataIntegrityViolationException.class.getName())
                && java.util.Arrays.equals(failure.getStackTrace(), error.getStackTrace())));
    }

    /**
     * 食事の正確な重量と更新世代を共通業務に渡し、成功時の契約を照合する。
     *
     * @throws Exception
     *     検証中に例外が発生した場合
     */
    @Test
    void writesOnlyAcceptedFields() throws Exception {
        var weight = new BigDecimal("150.1");
        var input = new Input(DAY, "LUNCH", null, List.of(new Selection(null, "01001", HASH, weight)));
        var edit = new Input(DAY, "LUNCH", "試験", List.of(new Selection(4L, "01001", null, weight)));
        when(mealService.create(7, input)).thenReturn(new MealRecord.Saved(9, 1));
        when(mealService.update(7, 9, 1, edit)).thenReturn(new MealRecord.Saved(9, 2));
        mvc.perform(post(MEALS, 7).header("Api-Key", KEY).contentType(MediaType.APPLICATION_JSON).content(INPUT))
                .andExpect(status().isOk()).andExpect(contract.matches(MEALS)).andExpect(jsonPath("$.data.meal_id").value(9));
        var update = "{" + HEADER + ",\"revision\":1,\"memo\":\"試験\",\"items\":[{\"detail_id\":4," + FOOD + "}]}";
        mvc.perform(put(MEAL, 7, 9).header("Api-Key", KEY).contentType(MediaType.APPLICATION_JSON).content(update))
                .andExpect(status().isOk()).andExpect(contract.matches(MEAL)).andExpect(jsonPath("$.data.revision").value(2));
        mvc.perform(delete(MEAL, 7, 9).header("Api-Key", KEY).param("revision", "2"))
                .andExpect(status().isOk()).andExpect(contract.matches(MEAL));
        verify(mealService).delete(7, 9, 2);
        verify(accessService, times(3)).checkNutritionUse(7L, KEY);
    }

    /**
     * 32ビットを超える既存明細IDはそのまま渡し、小数・桁超過や新規選択との併用を拒否する。
     *
     * @throws Exception
     *     検証中に例外が発生した場合
     */
    @Test
    void validatesStoredDetailId() throws Exception {
        var body = "{" + HEADER + ",\"revision\":1,\"items\":[{\"detail_id\":2147483648," + FOOD + "}]}";
        for (var invalid : List.of(body.replace("2147483648", "1.5"), body.replace("2147483648", "9223372036854775808"),
                body.replace(FOOD, ITEM))) {
            mvc.perform(put(MEAL, 7, 9).header("Api-Key", KEY).contentType(MediaType.APPLICATION_JSON).content(invalid))
                    .andExpect(status().isBadRequest()).andExpect(contract.matches(MEAL));
        }
        verifyNoInteractions(mealService);
        var selection = new Selection(2147483648L, "01001", null, new BigDecimal("150.1"));
        var edit = new Input(DAY, "LUNCH", null, List.of(selection));
        when(mealService.update(7, 9, 1, edit)).thenReturn(new MealRecord.Saved(9, 2));
        mvc.perform(put(MEAL, 7, 9).header("Api-Key", KEY).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(contract.matches(MEAL)).andExpect(jsonPath("$.data.revision").value(2));
        verify(mealService).update(7, 9, 1, edit);
    }

    /**
     * お気に入りは本文なしで登録でき、旧形式の版指定を拒否する。
     *
     * @throws Exception
     *     検証中に例外が発生した場合
     */
    @Test
    void registersFavoriteWithoutBody() throws Exception {
        mvc.perform(put(FAVORITE, 7, "01001").header("Api-Key", KEY).contentType(MediaType.APPLICATION_JSON)
                .content("{\"version_id\":1}")).andExpect(status().isBadRequest()).andExpect(contract.matches(FAVORITE));
        verifyNoInteractions(mealService);
        mvc.perform(put(FAVORITE, 7, "01001").header("Api-Key", KEY))
                .andExpect(status().isOk()).andExpect(contract.matches(FAVORITE));
        verify(mealService).register(7, "01001");
    }

    /**
     * 一覧のメモ非開示、保存時の出典、再利用の廃止分とよく利用する食品を確認する。
     *
     * @throws Exception
     *     検証中に例外が発生した場合
     */
    @Test
    void returnsOnlyPublicFields() throws Exception {
        var source = new FoodCitation("試験版", DAY, null, 1, "試験", "https://example.invalid");
        var weight = BigDecimal.valueOf(100);
        var food = new Food("01001", "試験", "01", "分類", null, weight, HASH);
        var values = List.of(new Nutrient("NA", "試験", "mg", 1, null, "TRACE", null, false, null, "Tr", 1));
        var item = new MealRecord.Item(4L, food, weight, values, source);
        var total = new MealRecord.Total("NA", "試験", "mg", 1, null, "UNKNOWN", 0, 1, List.of("TRACE"));
        var meal = new MealRecord(9L, 2, DAY, "LUNCH", "試験", List.of(item), List.of(total), List.of(source));
        when(mealService.detail(7, 9)).thenReturn(meal);
        when(mealService.history(7, DAY, DAY, null, 0)).thenReturn(new MealRecord.History(List.of(meal), 0, false));
        when(mealService.reuse(7, 9, DAY, "LUNCH")).thenReturn(new MealRecord.Draft(DAY, "LUNCH", source, List.of(
                new Candidate("01001", weight, "旧", null, true, food, values),
                new Candidate("01002", weight, "廃止", null, false, null, List.of()))));
        when(mealService.favorites(7, 1)).thenReturn(new MealRecord.Favorites(source, List.of(
                new Favorite("01001", "旧", true, food), new Favorite("01002", "廃止", false, null)), 1, false));
        mvc.perform(get(MEALS, 7).header("Api-Key", KEY).param("from", DAY.toString()).param("to", DAY.toString()))
                .andExpect(status().isOk()).andExpect(contract.matches(MEALS))
                .andExpect(jsonPath("$.data.items[0].memo").doesNotExist());
        mvc.perform(get(MEAL, 7, 9).header("Api-Key", KEY))
                .andExpect(status().isOk()).andExpect(contract.matches(MEAL))
                .andExpect(jsonPath("$.data.items[0].food.version_id").doesNotExist());
        mvc.perform(post(REUSE, 7, 9).header("Api-Key", KEY).contentType(MediaType.APPLICATION_JSON)
                .content("{" + HEADER + "}")).andExpect(status().isOk()).andExpect(contract.matches(REUSE))
                .andExpect(jsonPath("$.data.items[1].available").value(false));
        mvc.perform(get(FAVORITES, 7).header("Api-Key", KEY).param("page", "1"))
                .andExpect(status().isOk()).andExpect(contract.matches(FAVORITES))
                .andExpect(jsonPath("$.data.items[1].food").doesNotExist());
        mvc.perform(put(FAVORITE, 7, "01001").header("Api-Key", KEY).contentType(MediaType.APPLICATION_JSON)
                .content("{}")).andExpect(status().isOk()).andExpect(contract.matches(FAVORITE));
        verify(mealService).register(7, "01001");
        mvc.perform(delete(FAVORITE, 7, "01001").header("Api-Key", KEY))
                .andExpect(status().isOk()).andExpect(contract.matches(FAVORITE));
        verify(mealService).unregister(7, "01001");
        verify(accessService, times(6)).checkNutritionUse(7L, KEY);
    }

    /**
     * 他人の食事と入力不正は同じ応答にし、世代競合だけ再取得を案内する。
     *
     * @throws Exception
     *     検証中に例外が発生した場合
     */
    @Test
    void rejectsUnauthorizedAndStaleOperations() throws Exception {
        mvc.perform(get(MEAL, 7, 9)).andExpect(status().isBadRequest()).andExpect(contract.matches(MEAL));
        mvc.perform(get(MEAL, 7, "bad").header("Api-Key", KEY)).andExpect(status().isBadRequest());
        verifyNoInteractions(accessService);
        var denied = new FoodSelectionException(FoodSelectionException.Reason.INVALID);
        doThrow(denied).when(accessService).checkNutritionUse(8L, KEY);
        mvc.perform(post(MEALS, 8).header("Api-Key", KEY).contentType(MediaType.APPLICATION_JSON).content("bad"))
                .andExpect(status().isBadRequest()).andExpect(contract.matches(MEALS));
        verify(accessService).checkNutritionUse(8L, KEY);
        verifyNoInteractions(mealService);
        when(mealService.detail(7, 9)).thenThrow(denied);
        mvc.perform(get(MEAL, 7, 9).header("Api-Key", KEY)).andExpect(status().isBadRequest())
                .andExpect(contract.matches(MEAL)).andExpect(jsonPath("$.error.reason").doesNotExist());
        doThrow(new FoodSelectionException(FoodSelectionException.Reason.STALE_MEAL))
                .when(mealService).delete(7, 9, 1);
        mvc.perform(delete(MEAL, 7, 9).header("Api-Key", KEY).param("revision", "1"))
                .andExpect(status().isBadRequest()).andExpect(contract.matches(MEAL))
                .andExpect(jsonPath("$.error.reason").value("STALE_MEAL"));
    }

    /**
     * 所有者・計算値・重複・不正な型や日付の指定を保存前に拒否する。
     *
     * @throws Exception
     *     検証中に例外が発生した場合
     */
    @Test
    void rejectsInjectedAndMalformedFields() throws Exception {
        for (var body : List.of("[]", "{" + HEADER + "}", INPUT + "{}", INPUT.replace("01-01", "02-30"),
                INPUT.replace("2024-", "24-"), INPUT.replace("150.1", "\"150.1\""), INPUT.replace("\"01001\"", "10001"),
                INPUT.replace("150.1", "2,\"weight_g\":1"), INPUT.replace(HASH, "invalid"), INPUT.replace(ITEM, FOOD),
                INPUT.replace(ITEM, ITEM + ",\"total\":0"), INPUT.replace(ITEM, ITEM + ",\"detail_id\":null"),
                INPUT.replace(HEADER, HEADER + ",\"user_id\":1"),
                INPUT.replace(HEADER, HEADER + ",\"seq_user_id\":1"), INPUT.replace(HEADER, HEADER + ",\"totals\":[]"),
                INPUT.replace("{" + ITEM + "}", "null"))) {
            mvc.perform(post(MEALS, 7).header("Api-Key", KEY).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest()).andExpect(contract.matches(MEALS));
        }
        for (var request : List.of(get(MEALS, 7), get(MEAL, 7, 9), get(FAVORITES, 7),
                delete(MEAL, 7, 9), delete(FAVORITE, 7, "01001"))) {
            mvc.perform(request.header("Api-Key", KEY).content("{}")).andExpect(status().isBadRequest());
        }
        verifyNoInteractions(mealService);
    }
}
