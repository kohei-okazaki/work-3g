package jp.co.ha.dashboard.food.controller;

import java.util.Map;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import jp.co.ha.common.web.controller.BaseWebController;
import jp.co.ha.dashboard.food.service.FoodDashboardService;
import jp.co.ha.dashboard.view.DashboardView;

/**
 * ログイン中の利用者に公開版の食品検索・詳細を提供する。
 *
 * @version 1.0.0
 */
@Controller
@RequestMapping("/foods")
public class FoodDashboardController implements BaseWebController {

    /** 食品画面の表示処理 */
    private final FoodDashboardService foodDashboardService;

    /**
     * 食品画面の処理を受け取る。
     *
     * @param foodDashboardService
     *     食品画面の表示処理
     */
    FoodDashboardController(FoodDashboardService foodDashboardService) {
        this.foodDashboardService = foodDashboardService;
    }

    /**
     * 先頭または同じ版の続きから食品を検索する。
     *
     * @param params
     *     検索条件、ページ、版
     * @param model
     *     表示項目
     * @return 検索画面
     */
    @GetMapping
    public String search(@RequestParam Map<String, String> params, Model model) {
        foodDashboardService.search(params, model);
        return getView(model, DashboardView.FOOD_SEARCH);
    }

    /**
     * 可食部100 gで初期表示する。
     *
     * @param foodNo
     *     食品番号
     * @param params
     *     版と戻り先の検索条件
     * @param model
     *     表示項目
     * @return 詳細画面
     */
    @GetMapping("/{food_no}")
    public String detail(@PathVariable("food_no") String foodNo,
            @RequestParam Map<String, String> params, Model model) {
        foodDashboardService.detail(foodNo, params, "100", model);
        return getView(model, DashboardView.FOOD_DETAIL);
    }

    /**
     * 入力した摂取重量はURLに含めず再計算する。
     *
     * @param foodNo
     *     食品番号
     * @param params
     *     可食部の重量、版と戻り先の検索条件
     * @param model
     *     表示項目
     * @return 詳細画面
     */
    @PostMapping("/{food_no}")
    public String calculate(@PathVariable("food_no") String foodNo,
            @RequestParam Map<String, String> params, Model model) {
        foodDashboardService.detail(foodNo, params, params.getOrDefault("weight_g", ""), model);
        return getView(model, DashboardView.FOOD_DETAIL);
    }
}
