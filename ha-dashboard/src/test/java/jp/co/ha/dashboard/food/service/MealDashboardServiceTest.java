package jp.co.ha.dashboard.food.service;

import static jp.co.ha.business.food.FoodSelectionException.Reason.INVALID;
import static jp.co.ha.business.food.FoodSelectionException.Reason.NOT_PUBLISHED;
import static jp.co.ha.business.food.FoodSelectionException.Reason.STALE_MEAL;
import static jp.co.ha.business.food.FoodSelectionException.Reason.VERSION_CHANGED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.ObjectOutputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.dto.FoodCatalog.Food;
import jp.co.ha.business.food.dto.FoodCatalog.Serving;
import jp.co.ha.business.food.dto.FoodDetail;
import jp.co.ha.business.food.dto.MealRecord;
import jp.co.ha.business.food.dto.MealRecord.Candidate;
import jp.co.ha.business.food.dto.MealRecord.Draft;
import jp.co.ha.business.food.dto.MealRecord.History;
import jp.co.ha.business.food.service.FoodReferenceService;
import jp.co.ha.business.food.service.MealService;
import jp.co.ha.dashboard.food.form.MealForm;
import jp.co.ha.db.dto.FoodVersionInfo;
import jp.co.ha.db.entity.FoodMt;

/**
 * 食事の下書き、版の切替と再入力の試験。
 *
 * @version 1.0.0
 */
public class MealDashboardServiceTest {

    /** 入力日。 */
    private static final LocalDate DATE = LocalDate.of(2025, 1, 1);
    /** 食事の業務処理。 */
    private final MealService mealService = mock(MealService.class);
    /** 食品の検索と換算。 */
    private final FoodReferenceService foodReferenceService = mock(FoodReferenceService.class);
    /** 試験対象。 */
    private final MealDashboardService mealDashboardService = new MealDashboardService(mealService, foodReferenceService);
    /** 本人のセッション。 */
    private final MockHttpSession session = new MockHttpSession();

    /**
     * 確認画面の明細を含めたセッションの保存と表示内容の保護を確認する。
     *
     * @throws IOException
     *     下書きを直列化できない場合
     */
    @Test
    void supportsSessionPersistence() throws IOException {
        var confirm = edit(pick(), "confirm", Map.of("memo", "記録用"));
        assertEquals(true, confirm.get("confirm"));
        var draft = session.getAttribute(MealDashboardService.class.getName() + ".draft");
        assertEquals("MealDraft", draft.toString());
        try (var stream = new ObjectOutputStream(OutputStream.nullOutputStream())) {
            stream.writeObject(draft);
        }
    }

    /** 所有者、下書きと確認の一致が必要。 */
    @Test
    void rejectsStaleAndForeignDrafts() {
        var input = new ExtendedModelMap();
        mealDashboardService.input(1, Map.of(), session, input);
        var original = draft(input);
        var foreign = new ExtendedModelMap();
        mealDashboardService.input(2, original, session, foreign);
        assertTrue(foreign.containsKey("problem"));
        assertFalse(foreign.containsKey("form"));
        var flash = new RedirectAttributesModelMap();
        assertEquals("/meals", mealDashboardService.save(1, original, session, flash));
        assertTrue(flash.getFlashAttributes().containsKey("problem"));
        var invalid = edit(input, "confirm", Map.of("date", "x", "memo", "食".repeat(501), "mealType", "x"));
        var errors = (Map<?, ?>) invalid.get("errors");
        assertTrue(errors.keySet().containsAll(List.of("date", "memo", "type", "items")));
        assertEquals(false, invalid.get("confirm"));
        assertTrue(edit(input, "confirm", Map.of()).containsKey("problem"));
        assertTrue(edit(invalid, "remove", Map.of("index", "3")).containsKey("problem"));
        verify(mealService, never()).create(eq(1L), any());
    }

    /** 確認後の公開版変更では再計算してから再確認を求める。 */
    @Test
    void requiresConfirmationAfterChange() {
        var input = pick();
        var confirmed = edit(input, "confirm", Map.of("memo", "入力保持", "weight0", "123.4"));
        assertEquals(true, confirmed.get("confirm"));
        when(mealService.create(eq(1L), any())).thenThrow(new FoodSelectionException(VERSION_CHANGED));
        var flash = new RedirectAttributesModelMap();
        String path = mealDashboardService.save(1, draft(confirmed), session, flash);
        assertTrue(path.startsWith("/meals/input?draft="));
        assertTrue(flash.getFlashAttributes().get("problem").toString().contains("再確認"));
        var food = new FoodMt(8L, "01001", "01", "01", "訂正後", "訂正後", "生", BigDecimal.TEN, 0, null);
        var version = new FoodVersionInfo(8L, 1L, "試験", "2025-01", DATE, null, 1, "試験",
                "https://example.invalid", "test", null, 0, "PUBLISHED", DATE.atStartOfDay());
        when(foodReferenceService.findCurrent("01001")).thenReturn(Optional.of(new FoodDetail(version, food, List.of())));
        var preview = new MealRecord(null, 0, DATE, "LUNCH", "入力保持", List.of(), List.of(), List.of());
        when(mealService.preview(eq(1L), isNull(), isNull(), any()))
                .thenThrow(new FoodSelectionException(VERSION_CHANGED)).thenReturn(preview);
        var reloaded = new ExtendedModelMap();
        mealDashboardService.input(1, Map.of("draft", path.substring(path.indexOf('=') + 1)), session, reloaded);
        var form = (MealForm) reloaded.get("form");
        assertEquals("入力保持", form.memo());
        assertEquals(8L, form.rows().getFirst().versionId());
        assertEquals("123.4", form.rows().getFirst().weight());
        assertEquals(preview, reloaded.get("preview"));
        assertEquals(false, reloaded.get("confirm"));
        assertEquals("/meals", mealDashboardService.save(1, draft(reloaded), session, flash));
        verify(mealService).create(eq(1L), any());
    }

    /** 確定時のトランザクション障害では入力を残し、再確認まで保存させない。 */
    @Test
    void keepsDraftOnTransactionFailure() {
        var confirm = edit(pick(), "confirm", Map.of("memo", "再入力不要"));
        when(mealService.create(eq(1L), any())).thenThrow(new TransactionSystemException("internal"));
        var flash = new RedirectAttributesModelMap();
        String path = mealDashboardService.save(1, draft(confirm), session, flash);
        assertTrue(path.startsWith("/meals/input?draft="));
        assertTrue(flash.getFlashAttributes().get("problem").toString().contains("再度"));
        var retry = new ExtendedModelMap();
        mealDashboardService.input(1, Map.of("draft", path.substring(path.indexOf('=') + 1)), session, retry);
        assertEquals("再入力不要", ((MealForm) retry.get("form")).memo());
        assertEquals(false, retry.get("confirm"));
        assertEquals("/meals", mealDashboardService.save(1, draft(retry), session, flash));
        verify(mealService).create(eq(1L), any());
    }

    /** 再利用で廃止食品を残したまま確定できない。 */
    @Test
    void keepsDiscontinuedFoodUntilExplicitRemoval() {
        var retired = new Candidate("01001", BigDecimal.TEN, 7, "旧食品", null, false, null, List.of());
        when(mealService.reuseToday(1, 3)).thenReturn(new Draft(DATE, "DINNER", null, List.of(retired)));
        var input = new ExtendedModelMap();
        mealDashboardService.input(1, Map.of("reuse", "3"), session, input);
        var confirm = edit(input, "confirm", Map.of());
        assertEquals(false, confirm.get("confirm"));
        var errors = (Map<?, ?>) confirm.get("errors");
        assertTrue(errors.get("weight0").toString().contains("廃止"));
        var removed = edit(confirm, "remove", Map.of());
        assertTrue(((MealForm) removed.get("form")).rows().isEmpty());
        var invalid = edit(removed, "unknown", Map.of());
        assertTrue(invalid.containsKey("problem"));
    }

    /** 下書きの重量や行数とお気に入りのページを検証する。 */
    @Test
    void validatesWeightAndCapacity() {
        var input = pick();
        var invalid = edit(input, "calculate", Map.of("weight0", "1.22"));
        assertTrue(((Map<?, ?>) invalid.get("errors")).containsKey("weight0"));
        var page = edit(invalid, "favorites", Map.of("index", "2"));
        verify(mealService).favorites(1, 2);
        var row = ((MealForm) page.get("form")).rows().getFirst();
        assertEquals("1.22", row.weight());
        var current = edit(page, "calculate", Map.of("weight0", "10"));
        for (int i = 1; i < 30; i++) {
            current = edit(current, "add", Map.of("food_no", "01001", "version_id", "7"));
        }
        var full = edit(current, "add", Map.of("food_no", "01001", "version_id", "7"));
        assertTrue(full.get("problem").toString().contains("30件"));
        assertEquals(30, ((MealForm) full.get("form")).rows().size());
    }

    /** 削除後に空になった末尾のページから前へ戻り、入力不正を区別する。 */
    @Test
    void restoresHistoryPage() {
        var model = new ExtendedModelMap();
        model.addAttribute("deleted", true);
        var previous = new History(List.of(), 0, false);
        when(mealService.history(1, DATE, DATE, "LUNCH", 1)).thenReturn(new History(List.of(), 1, false));
        when(mealService.history(1, DATE, DATE, "LUNCH", 0)).thenReturn(previous);
        mealDashboardService.history(1, Map.of("date", DATE.toString(), "type", "LUNCH", "page", "1"), model);
        assertEquals(previous, model.get("history"));
        var invalid = new ExtendedModelMap();
        mealDashboardService.history(1, Map.of("page", "-"), invalid);
        assertTrue(invalid.containsKey("problem"));
        var flash = new RedirectAttributesModelMap();
        assertEquals("/meals", mealDashboardService.delete(1, Map.of("revision", "0"), flash));
        assertTrue(flash.getFlashAttributes().containsKey("problem"));
    }

    /** 再試行可能な障害と業務エラーの案内を区別し、内部情報を出さない。 */
    @Test
    void showsSafeFailureMessages() {
        var failure = new DataRetrievalFailureException("internal");
        when(mealService.history(1, DATE, DATE, null, 0)).thenThrow(failure);
        var history = new ExtendedModelMap();
        mealDashboardService.history(1, Map.of("date", DATE.toString()), history);
        assertTrue(history.get("problem").toString().contains("再度"));
        when(mealService.detail(1, 3)).thenThrow(failure);
        var input = new ExtendedModelMap();
        mealDashboardService.input(1, Map.of("edit", "3"), session, input);
        assertFalse(input.get("problem").toString().contains("internal"));
        when(mealService.favorites(1, 0)).thenThrow(new FoodSelectionException(NOT_PUBLISHED));
        var current = pick();
        assertTrue(current.get("favoriteProblem").toString().contains("公開前"));
        when(mealService.preview(eq(1L), isNull(), isNull(), any()))
                .thenThrow(new FoodSelectionException(STALE_MEAL), failure, new FoodSelectionException(INVALID));
        var stale = edit(current, "confirm", Map.of());
        assertTrue(stale.get("problem").toString().contains("開き直して"));
        var retry = edit(stale, "confirm", Map.of());
        assertTrue(retry.get("problem").toString().contains("再度"));
        assertNull(retry.get("preview"));
        assertEquals(false, edit(retry, "confirm", Map.of()).get("confirm"));
    }

    /**
     * 食品詳細から下書きを開始する。
     *
     * @return 入力画面の表示内容
     */
    private ExtendedModelMap pick() {
        var weight = BigDecimal.valueOf(100);
        var food = new Food("01001", "訂正前", "01", "穀類", "生", weight, 7);
        when(foodReferenceService.serving("01001", 7L, weight))
                .thenReturn(new Serving(null, food, 0, null, weight, List.of(), List.of()));
        var model = new ExtendedModelMap();
        mealDashboardService.edit(1, "pick", Map.of("food_no", "01001", "version_id", "7"), session, model);
        return model;
    }

    /**
     * 下書きの操作を実行する。
     *
     * @param before
     *     操作前の表示内容
     * @param action
     *     操作名
     * @param params
     *     入力内容
     * @return 操作結果
     */
    private ExtendedModelMap edit(ExtendedModelMap before, String action, Map<String, String> params) {
        var input = new HashMap<>(draft(before));
        input.putAll(params);
        var result = new ExtendedModelMap();
        mealDashboardService.edit(1, action, input, session, result);
        return result;
    }

    /**
     * 表示中の下書きを指定する。
     *
     * @param model
     *     表示内容
     * @return 下書き識別子の指定
     */
    private Map<String, String> draft(ExtendedModelMap model) {
        return Map.of("draft", (String) model.get("draft"));
    }
}
