package jp.co.ha.business.api.healthinfoapp;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import jp.co.ha.business.api.healthinfoapp.request.ExerciseListApiRequest;
import jp.co.ha.business.api.healthinfoapp.request.ExerciseRegistApiRequest;
import jp.co.ha.business.api.healthinfoapp.request.FoodCalculationApiRequest;
import jp.co.ha.business.api.healthinfoapp.request.FoodCategoryListApiRequest;
import jp.co.ha.business.api.healthinfoapp.request.FoodReferenceApiRequest;
import jp.co.ha.business.api.healthinfoapp.request.FoodSearchApiRequest;
import jp.co.ha.business.api.healthinfoapp.request.MealDeleteApiRequest;
import jp.co.ha.business.api.healthinfoapp.request.MealListApiRequest;
import jp.co.ha.business.api.healthinfoapp.request.MealReferenceApiRequest;
import jp.co.ha.business.api.healthinfoapp.request.MealRegistApiRequest;
import jp.co.ha.business.api.healthinfoapp.request.MealReuseApiRequest;
import jp.co.ha.business.api.healthinfoapp.request.MealUpdateApiRequest;
import jp.co.ha.business.api.healthinfoapp.request.NutrientListApiRequest;
import jp.co.ha.business.api.healthinfoapp.request.NutritionGoalReferenceApiRequest;
import jp.co.ha.business.api.healthinfoapp.request.NutritionGoalUpdateApiRequest;
import jp.co.ha.business.api.healthinfoapp.request.NutritionSummaryApiRequest;
import jp.co.ha.business.api.healthinfoapp.request.WorkoutDeleteApiRequest;
import jp.co.ha.business.api.healthinfoapp.request.WorkoutListApiRequest;
import jp.co.ha.business.api.healthinfoapp.request.WorkoutReferenceApiRequest;
import jp.co.ha.business.api.healthinfoapp.request.WorkoutRegistApiRequest;
import jp.co.ha.business.api.healthinfoapp.request.WorkoutUpdateApiRequest;
import jp.co.ha.business.food.dto.MealRecord.Input;
import jp.co.ha.business.food.dto.MealRecord.Selection;
import jp.co.ha.business.food.dto.NutritionSummary.Period;
import jp.co.ha.business.food.dto.NutritionTargets.Goals;
import jp.co.ha.business.workout.dto.ExerciseInputDefinition;
import jp.co.ha.business.workout.dto.WorkoutInput;

import tools.jackson.databind.json.JsonMapper;

/**
 * 一般APIの操作別リクエストが保持する項目と、認証情報の分離を検証する。
 *
 * @version 1.0.0
 */
public class AppApiRequestTest {

    /** JSONに含まれる公開項目を検査するためのマッパー */
    private final JsonMapper mapper = JsonMapper.builder().build();

    /**
     * ヘッダーとパスの値は要求本文から設定できず、本文にも含めない。
     */
    @Test
    void keepsCredentialsOutsideTheBody() {
        for (var type : List.of(ExerciseListApiRequest.class, WorkoutListApiRequest.class,
                FoodCategoryListApiRequest.class, MealListApiRequest.class, NutritionGoalReferenceApiRequest.class)) {
            var request = mapper.readValue("""
                    {"seqUserId":9,"seq_user_id":9,"apiKey":"injected","api_key":"injected"}
                    """, type);
            assertNull(request.getSeqUserId());
            assertNull(request.getApiKey());
            request.setSeqUserId(5L);
            request.setApiKey("test-header-only");
            var json = mapper.valueToTree(request);
            assertFalse(json.has("apiKey"));
            assertFalse(json.has("api_key"));
            assertFalse(json.has("seqUserId"));
            assertFalse(json.has("seq_user_id"));
        }
    }

    /**
     * 種目の絞り込みと実績IDを区別し、種目未指定と先頭ページの初期値を維持する。
     */
    @Test
    void distinguishesWorkoutIdsAndFilters() {
        var list = new WorkoutListApiRequest();
        assertNull(list.getExerciseId());
        assertEquals(0, list.getPage());
        list.setExerciseId(6L);
        list.setPage(2);
        assertEquals(6L, mapper.valueToTree(list).get("exercise_id").asLong());
        assertEquals(2, list.getPage());

        var exercise = new ExerciseRegistApiRequest();
        exercise.setExercise(new ExerciseInputDefinition("WALK", "試験用", null, "STEPS"));
        assertEquals("STEPS", exercise.getExercise().recordType());
        var registration = new WorkoutRegistApiRequest();
        registration.setWorkout(new WorkoutInput(LocalDate.of(2025, 1, 1), null, List.of()));
        var update = new WorkoutUpdateApiRequest();
        update.setWorkoutId(8L);
        update.setWorkout(registration.getWorkout());
        assertEquals(registration.getWorkout(), update.getWorkout());
        var detail = new WorkoutReferenceApiRequest();
        detail.setWorkoutId(update.getWorkoutId());
        var deletion = new WorkoutDeleteApiRequest();
        deletion.setWorkoutId(detail.getWorkoutId());
        assertEquals(8L, deletion.getWorkoutId());
    }

    /**
     * 食品番号の先頭ゼロと、検索・参照・重量換算で選択した版を保持する。
     */
    @Test
    void preservesFoodNumbersAndVersion() {
        var search = new FoodSearchApiRequest();
        search.setName("試験");
        search.setCategoryCode("01");
        search.setPage(1);
        search.setVersionId(4294967300L);
        assertEquals("試験", search.getName());
        assertEquals("01", search.getCategoryCode());
        assertEquals(1, search.getPage());
        var detail = new FoodReferenceApiRequest();
        detail.setFoodNo("01001");
        detail.setVersionId(search.getVersionId());
        var nutrients = new NutrientListApiRequest();
        nutrients.setVersionId(detail.getVersionId());
        var calculation = new FoodCalculationApiRequest();
        calculation.setFoodNo(detail.getFoodNo());
        calculation.setVersionId(nutrients.getVersionId());
        calculation.setWeightG(new BigDecimal("150.5"));
        assertEquals("01001", calculation.getFoodNo());
        assertEquals(4294967300L, calculation.getVersionId());
        assertEquals(new BigDecimal("150.5"), calculation.getWeightG());
    }

    /**
     * 更新時と削除時に食事IDと更新世代をそれぞれ保持する。
     */
    @Test
    void keepsMealIdAndRevisionSeparate() {
        var day = LocalDate.of(2025, 2, 1);
        var registration = new MealRegistApiRequest();
        registration.setMeal(new Input(day, "LUNCH", null,
                List.of(new Selection(null, "01001", 3L, BigDecimal.TEN))));
        var update = new MealUpdateApiRequest();
        update.setMeal(registration.getMeal());
        update.setMealId(7L);
        update.setRevision(2L);
        assertEquals("01001", update.getMeal().items().getFirst().foodNo());
        var detail = new MealReferenceApiRequest();
        detail.setMealId(update.getMealId());
        var deletion = new MealDeleteApiRequest();
        deletion.setMealId(detail.getMealId());
        deletion.setRevision(update.getRevision());
        assertEquals(7L, deletion.getMealId());
        assertEquals(2L, deletion.getRevision());
    }

    /**
     * 食事履歴の検索条件と再利用先の日付・食事区分を区別する。
     */
    @Test
    void keepsMealHistoryAndReuseDatesSeparate() {
        var list = new MealListApiRequest();
        list.setFrom(LocalDate.of(2025, 1, 1));
        list.setTo(LocalDate.of(2025, 1, 31));
        list.setMealType("LUNCH");
        list.setPage(2);
        assertTrue(list.getFrom().isBefore(list.getTo()));
        assertEquals(2, list.getPage());
        var draft = new MealReuseApiRequest();
        draft.setMealId(6L);
        draft.setDate(list.getTo().plusDays(1));
        draft.setMealType(list.getMealType());
        assertEquals(6L, draft.getMealId());
        assertEquals(LocalDate.of(2025, 2, 1), draft.getDate());
        assertEquals("LUNCH", draft.getMealType());
    }

    /**
     * 栄養集計の対象日と未指定の目標適用日、未設定の成分を区別する。
     */
    @Test
    void distinguishesMissingGoalsFromZero() {
        var summary = new NutritionSummaryApiRequest();
        summary.setPeriod(Period.WEEK);
        summary.setDate(LocalDate.of(2025, 1, 5));
        assertEquals(Period.WEEK, summary.getPeriod());
        var reference = new NutritionGoalReferenceApiRequest();
        assertNull(reference.getDate());
        reference.setDate(summary.getDate());
        assertEquals(LocalDate.of(2025, 1, 5), reference.getDate());
        var update = new NutritionGoalUpdateApiRequest();
        update.setGoals(new Goals(null, BigDecimal.ZERO, null, null));
        assertNull(update.getGoals().energyKcal());
        assertEquals(BigDecimal.ZERO, update.getGoals().proteinG());
    }
}
