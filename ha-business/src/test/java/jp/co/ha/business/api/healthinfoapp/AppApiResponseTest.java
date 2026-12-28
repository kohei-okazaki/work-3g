package jp.co.ha.business.api.healthinfoapp;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import jp.co.ha.business.api.healthinfoapp.response.ExerciseListApiResponse;
import jp.co.ha.business.api.healthinfoapp.response.ExerciseRegistApiResponse;
import jp.co.ha.business.api.healthinfoapp.response.FavoriteFoodDeleteApiResponse;
import jp.co.ha.business.api.healthinfoapp.response.FoodCalculation;
import jp.co.ha.business.api.healthinfoapp.response.FoodCalculationApiResponse;
import jp.co.ha.business.api.healthinfoapp.response.FoodSearchApiResponse;
import jp.co.ha.business.api.healthinfoapp.response.FoodSearchPage;
import jp.co.ha.business.api.healthinfoapp.response.FoodSource;
import jp.co.ha.business.api.healthinfoapp.response.InvalidRequestResponse;
import jp.co.ha.business.api.healthinfoapp.response.MealDeleteApiResponse;
import jp.co.ha.business.api.healthinfoapp.response.MealRegistApiResponse;
import jp.co.ha.business.api.healthinfoapp.response.MealUpdateApiResponse;
import jp.co.ha.business.api.healthinfoapp.response.WorkoutDeleteApiResponse;
import jp.co.ha.business.api.healthinfoapp.response.WorkoutRegistApiResponse;
import jp.co.ha.business.api.healthinfoapp.response.WorkoutUpdateApiResponse;
import jp.co.ha.business.food.dto.FoodCatalog.Food;
import jp.co.ha.business.food.dto.MealRecord.Saved;
import jp.co.ha.db.dto.ExerciseDefinition;

/**
 * 一般APIの応答が公開契約の項目だけを指定の形式で返すことを検証する。
 *
 * @version 1.0.0
 */
public class AppApiResponseTest {

    /** Spring MVCと同様に応答型の変換設定を使用する。 */
    private final JsonMapper mapper = JsonMapper.builder().build();

    /**
     * 追加・登録の結果は数値のID、更新・削除・解除の結果は結果区分だけで返す。
     */
    @Test
    void distinguishesIdsAndResultOnlyResponses() {
        var registered = mapper.readTree("""
                {"result":"0","data":4294967300}
                """);
        assertEquals(registered, mapper.valueToTree(new ExerciseRegistApiResponse(4294967300L)));
        assertEquals(registered, mapper.valueToTree(new WorkoutRegistApiResponse(4294967300L)));
        var success = mapper.readTree("""
                {"result":"0"}
                """);
        for (var response : List.of(new WorkoutUpdateApiResponse(), new WorkoutDeleteApiResponse(),
                new MealDeleteApiResponse(), new FavoriteFoodDeleteApiResponse())) {
            assertEquals(success, mapper.valueToTree(response));
        }
    }

    /**
     * 登録結果や検索結果がない場合にdataがnullの成功応答を生成しない。
     */
    @Test
    void rejectsMissingData() {
        assertThrows(NullPointerException.class, () -> new MealRegistApiResponse(null));
        assertThrows(NullPointerException.class, () -> new FoodSearchApiResponse(null));
    }

    /**
     * Serviceが後から設定した処理結果も、データを渡して作成した応答と同じ形式で返す。
     */
    @Test
    void populatesResponseAfterValidation() {
        var response = new WorkoutRegistApiResponse();
        assertThrows(NullPointerException.class, response::getData);
        assertThrows(NullPointerException.class, () -> response.setData(null));
        response.setData(4294967300L);
        assertEquals(mapper.valueToTree(new WorkoutRegistApiResponse(4294967300L)),
                mapper.valueToTree(response));
    }

    /**
     * 取得後に元のリストを変更しても公開する種目の一覧と順序は変化しない。
     */
    @Test
    void snapshotsExerciseList() {
        var exercises = new ArrayList<ExerciseDefinition>();
        exercises.add(new ExerciseDefinition(7L, "WALK", "歩行", "試験", null, "STEPS"));
        var response = new ExerciseListApiResponse(exercises);
        var populated = new ExerciseListApiResponse();
        populated.setData(exercises);
        exercises.clear();
        assertEquals(response.getData(), populated.getData());
        assertEquals(1, response.getData().size());
        assertThrows(UnsupportedOperationException.class, () -> response.getData().clear());
        var json = mapper.valueToTree(response);
        assertEquals(7L, json.at("/data/0/exercise_id").asLong());
        assertEquals("STEPS", json.at("/data/0/record_type").asString());
        assertFalse(json.at("/data/0").has("exerciseId"));
    }

    /**
     * 訂正日がない出典でも項目を保持し、重量換算した場合だけ換算フラグを返す。
     */
    @Test
    void distinguishesSourceFromCalculation() {
        var day = LocalDate.of(2025, 1, 1);
        var source = new FoodSource("試験版", day, null, 0, "試験", "https://example.invalid", false);
        var page = new FoodSearchApiResponse(new FoodSearchPage(source, List.of(), 0, false));
        var json = mapper.valueToTree(page);
        assertTrue(json.at("/data/source/correction_date").isNull());
        assertFalse(json.at("/data/source").has("calculated"));
        assertFalse(json.at("/data/has_next").asBoolean());

        var calculated = new FoodSource("試験版", day, null, 0, "試験", "https://example.invalid", true);
        var food = new Food("01001", "試験", "01", "分類", null, BigDecimal.valueOf(100), "a".repeat(64));
        var response = new FoodCalculationApiResponse(
                new FoodCalculation(calculated, food, BigDecimal.TEN, List.of(), List.of()));
        var values = mapper.valueToTree(response);
        assertTrue(values.at("/data/source/calculated").asBoolean());
        assertEquals("01001", values.at("/data/food/food_no").asString());
        assertTrue(values.at("/data/base_nutrients").isArray());
    }

    /**
     * 登録と更新で同じ食事IDを返し、明細やメモを含めない。
     */
    @Test
    void exposesOnlyTheSavedMealIdAndRevision() {
        var registration = new MealRegistApiResponse(new Saved(7L, 1L));
        var update = new MealUpdateApiResponse(new Saved(7L, 2L));
        assertEquals(mapper.readTree("""
                {"result":"0","data":{"meal_id":7,"revision":1}}
                """), mapper.readTree(mapper.writeValueAsString(registration)));
        assertEquals(mapper.readTree("""
                {"result":"0","data":{"meal_id":7,"revision":2}}
                """), mapper.readTree(mapper.writeValueAsString(update)));
    }

    /**
     * 再選択の理由を入力エラーに出力せず、再取得が必要な場合だけ理由を付ける。
     */
    @Test
    void addsOnlyPublicReasonsToErrors() {
        var invalid = mapper.valueToTree(new InvalidRequestResponse("入力エラー", null));
        assertEquals("1", invalid.get("result").asString());
        assertEquals("CW0017", invalid.at("/error/code").asString());
        assertFalse(invalid.get("error").has("reason"));
        var stale = mapper.valueToTree(new InvalidRequestResponse("入力エラー", "STALE_MEAL"));
        assertEquals("STALE_MEAL", stale.at("/error/reason").asString());
    }
}
