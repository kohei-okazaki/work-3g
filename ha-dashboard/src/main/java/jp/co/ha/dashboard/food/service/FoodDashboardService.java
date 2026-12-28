package jp.co.ha.dashboard.food.service;

import java.math.BigDecimal;
import java.util.Map;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.ui.Model;

import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.service.FoodReferenceService;
import jp.co.ha.dashboard.food.form.NutritionPeriod;

/**
 * 検索条件を保持し、現在の参照結果を画面に渡す。
 *
 * @version 1.0.0
 */
@Service
public class FoodDashboardService {

    /** 食品の検索と重量換算 */
    private final FoodReferenceService foodReferenceService;
    /** 再試行の案内 */
    private static final String RETRY = "食品情報を取得できません。時間をおいて再度お試しください。";

    /**
     * 現在の参照処理を受け取る。
     *
     * @param foodReferenceService
     *     食品の検索と重量換算
     */
    FoodDashboardService(FoodReferenceService foodReferenceService) {
        this.foodReferenceService = foodReferenceService;
    }

    /**
     * 空欄は絞り込みなしとして扱う。
     *
     * @param params
     *     検索条件
     * @param model
     *     表示項目
     */
    public void search(Map<String, String> params, Model model) {
        String name = params.getOrDefault("name", "").strip();
        String category = params.getOrDefault("category_code", "");
        model.addAttribute("name", name);
        model.addAttribute("category", category);
        navigation(params, model);
        try {
            int page = Integer.parseInt(params.getOrDefault("page", "0"));
            var result = foodReferenceService.search(name.isEmpty() ? null : name,
                    category.isEmpty() ? null : category, page);
            model.addAttribute("result", result);
            model.addAttribute("source", result.catalog().source());
        } catch (FoodSelectionException e) {
            model.addAttribute("problem", message(e));
        } catch (NumberFormatException e) {
            model.addAttribute("problem", "ページを確認し、検索し直してください。");
        } catch (DataAccessException e) {
            model.addAttribute("problem", RETRY);
        }
    }

    /**
     * 入力エラーの際は前回の換算値を表示しない。
     *
     * @param foodNo
     *     食品番号
     * @param params
     *     戻り先の検索条件
     * @param weight
     *     入力された摂取重量
     * @param model
     *     表示項目
     */
    public void detail(String foodNo, Map<String, String> params, String weight, Model model) {
        model.addAttribute("foodNo", foodNo);
        navigation(params, model);
        model.addAttribute("name", params.getOrDefault("name", ""));
        model.addAttribute("category", params.getOrDefault("category_code", ""));
        model.addAttribute("page", params.getOrDefault("page", "0"));
        model.addAttribute("weight", weight);
        try {
            BigDecimal grams = weight.matches("[0-9]+(\\.[0-9]+)?") ? new BigDecimal(weight) : null;
            if (!FoodReferenceService.validWeight(grams)) {
                model.addAttribute("weightError", true);
                return;
            }
            var serving = foodReferenceService.serving(foodNo, grams);
            model.addAttribute("serving", serving);
            model.addAttribute("source", serving.source());
        } catch (FoodSelectionException e) {
            model.addAttribute("problem", message(e));
        } catch (NumberFormatException e) {
            model.addAttribute("problem", "食品検索から食品を選び直してください。");
        } catch (DataAccessException e) {
            model.addAttribute("problem", RETRY);
        }
    }

    /**
     * 空の下書き識別子を除き、検索・詳細・換算に同じ復帰条件を渡す。
     *
     * @param params
     *     画面の入力
     * @param model
     *     表示項目
     */
    private void navigation(Map<String, String> params, Model model) {
        String draft = params.getOrDefault("draft", "");
        model.addAttribute("draft", draft.isBlank() ? null : draft);
        model.addAttribute("origin", NutritionPeriod.parse(params.get("nutrition")));
    }

    /**
     * マスタ未登録と選択後の変更を区別して次の操作を案内する。
     *
     * @param failure
     *     選択できない理由
     * @return 利用者向けの案内
     */
    private String message(FoodSelectionException failure) {
        return switch (failure.reason()) {
            case NO_MASTER -> "食品成分表が未登録です。取込後にご利用ください。";
            case FOOD_CHANGED -> "食品成分表が更新されました。先頭から検索し直してください。";
            case INVALID, STALE_MEAL -> "検索条件を確認し、食品を選び直してください。";
        };
    }
}
