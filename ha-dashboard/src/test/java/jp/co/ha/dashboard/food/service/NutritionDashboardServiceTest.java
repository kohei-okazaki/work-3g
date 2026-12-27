package jp.co.ha.dashboard.food.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import jp.co.ha.business.food.dto.NutritionSummary.Period;
import jp.co.ha.business.food.dto.NutritionTargets;
import jp.co.ha.business.food.dto.NutritionTargets.Goals;
import jp.co.ha.business.food.service.NutritionService;
import jp.co.ha.dashboard.food.form.NutritionGoalForm;
import jp.co.ha.dashboard.food.form.NutritionPeriod;

/**
 * 入力エラーと取得・保存の失敗時に誤った表示や更新をしないことを確認する。
 *
 * @version 1.0.0
 */
public class NutritionDashboardServiceTest {

    /** 目標と集計の呼出先 */
    private final NutritionService nutritionService = mock(NutritionService.class);
    /** 認証本人の画面処理 */
    private final NutritionDashboardService nutritionDashboardService = new NutritionDashboardService(nutritionService);

    /** 不正な期間を照会せず、外部への復帰指定も受け付けない。 */
    @Test
    void rejectsInvalidSelection() {
        for (String invalid : new String[] { "2024-02-30", "1000-12-31", "2099-01-01", "" }) {
            var model = new ExtendedModelMap();
            nutritionDashboardService.summary(42L, Map.of("date", invalid), model);
            assertEquals(invalid, model.get("date"));
            assertEquals(false, model.get("invalidPeriod"));
            assertNull(model.get("summary"));
        }
        var model = new ExtendedModelMap();
        nutritionDashboardService.summary(42L, Map.of("period", "YEAR"), model);
        assertEquals(true, model.get("invalidPeriod"));
        assertNull(NutritionPeriod.parse("https://example.test"));
        assertNull(NutritionPeriod.parse("DAY:2024-01-01&seqUserId=43"));
        assertEquals("/nutrition?period=WEEK&date=1001-01-01", NutritionPeriod.parse("WEEK:1001-01-01").path());
        verifyNoInteractions(nutritionService);
    }

    /** 取得失敗時は未登録・未設定として扱わず、例外の本文を表示しない。 */
    @Test
    void separatesFailureFromEmptyResults() {
        var model = new ExtendedModelMap();
        when(nutritionService.summary(42L, Period.MONTH, LocalDate.of(2024, 2, 29)))
                .thenThrow(new DataRetrievalFailureException("internal"));
        nutritionDashboardService.summary(42L, Map.of("date", "2024-02-29", "period", "MONTH"), model);
        assertNull(model.get("summary"));
        assertEquals("MONTH:2024-02-29", model.get("nutrition"));
        assertTrue(model.get("problem").toString().contains("取得できません"));
        assertFalse(model.get("problem").toString().contains("internal"));

        model.clear();
        when(nutritionService.goals(42L, null)).thenThrow(new TransactionSystemException("internal"));
        nutritionDashboardService.goals(42L, null, model);
        assertNull(model.get("goalForm"));
        assertTrue(model.get("problem").toString().contains("取得できません"));
    }

    /** 保存障害後は現在値で上書きせず、次の送信でも本人の4項目だけを渡す。 */
    @Test
    void retainsSubmittedValuesAndPeriod() {
        var form = new NutritionGoalForm("99999", "0.1", "9999.9", "");
        var goals = new Goals(new BigDecimal("99999"), new BigDecimal("0.1"), new BigDecimal("9999.9"), null);
        var result = new BeanPropertyBindingResult(form, "goalForm");
        String origin = "MONTH:2024-02-29";
        var flash = new RedirectAttributesModelMap();
        var current = new NutritionTargets(LocalDate.of(2024, 1, 1), new Goals(BigDecimal.ONE, null, null, null));
        when(nutritionService.goals(42L, null)).thenReturn(current);
        when(nutritionService.saveGoals(42L, goals)).thenThrow(new TransactionSystemException("internal"))
                .thenReturn(new NutritionTargets(LocalDate.of(2024, 2, 29), goals));
        assertEquals("/nutrition/goals?nutrition=" + origin,
                nutritionDashboardService.save(42L, form, result, origin, false, flash));
        assertTrue(flash.getFlashAttributes().containsKey("problem"));
        assertEquals("NutritionGoalForm", form.toString());
        var retry = new ExtendedModelMap();
        retry.putAll(flash.getFlashAttributes());
        nutritionDashboardService.goals(42L, origin, retry);
        assertSame(form, retry.get("goalForm"));
        assertEquals(current.effectiveFrom(), retry.get("effectiveFrom"));
        assertEquals("/nutrition?period=MONTH&date=2024-02-29",
                nutritionDashboardService.save(42L, form, result, origin, false, new RedirectAttributesModelMap()));
        verify(nutritionService, times(2)).saveGoals(42L, goals);
    }
}
