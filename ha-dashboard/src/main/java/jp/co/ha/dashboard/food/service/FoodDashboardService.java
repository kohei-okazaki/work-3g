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
 * 検索条件を保持し、公開版の参照結果を画面に渡す。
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
     * 公開版の参照処理を受け取る。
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
            Long version = params.containsKey("version_id") ? Long.valueOf(params.get("version_id")) : null;
            var result = foodReferenceService.search(name.isEmpty() ? null : name,
                    category.isEmpty() ? null : category, page, version);
            model.addAttribute("result", result);
            model.addAttribute("version", result.catalog().version());
        } catch (FoodSelectionException e) {
            model.addAttribute("problem", message(e));
        } catch (NumberFormatException e) {
            model.addAttribute("problem", "ページと版を確認し、検索し直してください。");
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
     *     版と戻り先の検索条件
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
        model.addAttribute("versionId", params.get("version_id"));
        model.addAttribute("weight", weight);
        try {
            long version = Long.parseLong(params.get("version_id"));
            BigDecimal grams = weight.matches("[0-9]+(\\.[0-9]+)?") ? new BigDecimal(weight) : null;
            if (!FoodReferenceService.validWeight(grams)) {
                model.addAttribute("weightError", true);
                return;
            }
            var serving = foodReferenceService.serving(foodNo, version, grams);
            model.addAttribute("serving", serving);
            model.addAttribute("version", serving.version());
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
     * 公開前と版変更を区別して次の操作を案内する。
     *
     * @param failure
     *     選択できない理由
     * @return 利用者向けの案内
     */
    private String message(FoodSelectionException failure) {
        return switch (failure.reason()) {
            case NOT_PUBLISHED -> "食品成分表の公開前です。公開後にご利用ください。";
            case VERSION_CHANGED -> "食品成分表が更新されました。先頭から検索し直してください。";
            case INVALID, STALE_MEAL -> "検索条件を確認し、食品を選び直してください。";
        };
    }
}
