package jp.co.ha.dashboard.food.controller;

import java.util.Map;

import jakarta.validation.Valid;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jp.co.ha.common.web.controller.BaseWebController;
import jp.co.ha.dashboard.food.form.NutritionGoalForm;
import jp.co.ha.dashboard.food.service.NutritionDashboardService;
import jp.co.ha.dashboard.security.DashboardAuthInfo;
import jp.co.ha.dashboard.security.MultiSubmitToken;
import jp.co.ha.dashboard.view.DashboardView;

/**
 * 認証本人の栄養集計と摂取目標設定の画面を提供する。
 *
 * @version 1.0.0
 */
@Controller
@RequestMapping("/nutrition")
public class NutritionDashboardController implements BaseWebController {

    /** 集計と目標の画面入出力 */
    private final NutritionDashboardService nutritionDashboardService;

    /**
     * 栄養管理の画面処理を受け取る。
     *
     * @param nutritionDashboardService
     *     画面処理
     */
    NutritionDashboardController(NutritionDashboardService nutritionDashboardService) {
        this.nutritionDashboardService = nutritionDashboardService;
    }

    /**
     * 期間を切り替えるたびに本人の記録を再集計する。
     *
     * @param principal
     *     認証本人
     * @param params
     *     起点日と期間
     * @param model
     *     表示項目
     * @return 栄養管理画面
     */
    @GetMapping
    public String summary(@AuthenticationPrincipal DashboardAuthInfo principal,
            @RequestParam Map<String, String> params, Model model) {
        nutritionDashboardService.summary(principal.getSeqUserId(), params, model);
        return getView(model, DashboardView.NUTRITION);
    }

    /**
     * 当日の目標または入力エラー後のフォームを表示する。
     *
     * @param principal
     *     認証本人
     * @param nutrition
     *     元の集計条件
     * @param model
     *     表示項目
     * @return 目標設定画面
     */
    @GetMapping("/goals")
    @MultiSubmitToken(DashboardView.NUTRITION_GOALS)
    public String goals(@AuthenticationPrincipal DashboardAuthInfo principal,
            @RequestParam(value = "nutrition", required = false) String nutrition, Model model) {
        nutritionDashboardService.goals(principal.getSeqUserId(), nutrition, model);
        return getView(model, DashboardView.NUTRITION_GOALS);
    }

    /**
     * 目標を本人に限って確定し、再入力時にも新しい送信トークンを発行する。
     *
     * @param principal
     *     認証本人
     * @param form
     *     目標の入力値
     * @param result
     *     項目別の検証結果
     * @param nutrition
     *     元の集計条件
     * @param clear
     *     全解除の確認
     * @param flash
     *     再表示時の案内と入力
     * @return 再集計または再入力先への遷移
     */
    @PostMapping("/goals")
    @MultiSubmitToken(value = DashboardView.NUTRITION_GOALS, check = true)
    public String save(@AuthenticationPrincipal DashboardAuthInfo principal,
            @Valid @ModelAttribute("goalForm") NutritionGoalForm form, BindingResult result,
            @RequestParam(value = "nutrition", required = false) String nutrition,
            @RequestParam(value = "clear", required = false) String clear, RedirectAttributes flash) {
        return "redirect:" + nutritionDashboardService.save(principal.getSeqUserId(), form, result,
                nutrition, "confirmed".equals(clear), flash);
    }
}
