package jp.co.ha.dashboard.food.controller;

import java.util.Map;

import jakarta.servlet.http.HttpSession;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jp.co.ha.common.web.controller.BaseWebController;
import jp.co.ha.dashboard.food.service.MealDashboardService;
import jp.co.ha.dashboard.security.DashboardAuthInfo;
import jp.co.ha.dashboard.security.MultiSubmitToken;
import jp.co.ha.dashboard.view.DashboardView;

/**
 * ログインした本人の食事履歴と入力・確定操作を受け付ける。
 *
 * @version 1.0.0
 */
@Controller
@RequestMapping("/meals")
public class MealDashboardController implements BaseWebController {

    /** 食事画面の入出力 */
    private final MealDashboardService mealDashboardService;

    /**
     * 食事画面の処理を受け取る。
     *
     * @param mealDashboardService
     *     食事画面の入出力
     */
    MealDashboardController(MealDashboardService mealDashboardService) {
        this.mealDashboardService = mealDashboardService;
    }

    /**
     * 本人の食事と当時の成分を表示する。
     *
     * @param principal
     *     認証済みの本人
     * @param params
     *     画面の入力
     * @param model
     *     画面表示用データ
     * @return 履歴画面
     */
    @GetMapping
    @MultiSubmitToken(DashboardView.MEAL_HISTORY)
    public String history(@AuthenticationPrincipal DashboardAuthInfo principal,
            @RequestParam Map<String, String> params, Model model) {
        mealDashboardService.history(principal.getSeqUserId(), params, model);
        return getView(model, DashboardView.MEAL_HISTORY);
    }

    /**
     * 新規、編集、再利用、検索からの復帰を区別する。
     *
     * @param principal
     *     認証済みの本人
     * @param params
     *     画面の入力
     * @param session
     *     ログインセッション
     * @param model
     *     画面表示用データ
     * @return 入力画面
     */
    @GetMapping("/input")
    @MultiSubmitToken(DashboardView.MEAL_INPUT)
    public String input(@AuthenticationPrincipal DashboardAuthInfo principal,
            @RequestParam Map<String, String> params, HttpSession session, Model model) {
        mealDashboardService.input(principal.getSeqUserId(), params, session, model);
        return getView(model, DashboardView.MEAL_INPUT);
    }

    /**
     * 入力内容を保持し、指定された操作を行う。
     *
     * @param principal
     *     認証済みの本人
     * @param action
     *     入力中の操作
     * @param params
     *     画面の入力
     * @param session
     *     ログインセッション
     * @param model
     *     画面表示用データ
     * @return 入力画面または食品検索への遷移
     */
    @PostMapping("/edit/{action}")
    @MultiSubmitToken(DashboardView.MEAL_INPUT)
    public String edit(@AuthenticationPrincipal DashboardAuthInfo principal, @PathVariable("action") String action,
            @RequestParam Map<String, String> params, HttpSession session, Model model) {
        String search = mealDashboardService.edit(principal.getSeqUserId(), action, params, session, model);
        return search == null ? getView(model, DashboardView.MEAL_INPUT) : "redirect:" + search;
    }

    /**
     * 確認した下書きを一度だけ確定する。
     *
     * @param principal
     *     認証済みの本人
     * @param params
     *     画面の入力
     * @param session
     *     ログインセッション
     * @param flash
     *     処理結果の案内
     * @return 栄養管理、履歴または再確認画面への遷移
     */
    @PostMapping("/save")
    @MultiSubmitToken(value = DashboardView.MEAL_INPUT, check = true)
    public String save(@AuthenticationPrincipal DashboardAuthInfo principal,
            @RequestParam Map<String, String> params, HttpSession session, RedirectAttributes flash) {
        return "redirect:" + mealDashboardService.save(principal.getSeqUserId(), params, session, flash);
    }

    /**
     * 本人が確認した食事を削除する。
     *
     * @param principal
     *     認証済みの本人
     * @param params
     *     画面の入力
     * @param flash
     *     処理結果の案内
     * @return 元の期間の履歴への遷移
     */
    @PostMapping("/delete")
    @MultiSubmitToken(value = DashboardView.MEAL_HISTORY, check = true)
    public String delete(@AuthenticationPrincipal DashboardAuthInfo principal,
            @RequestParam Map<String, String> params, RedirectAttributes flash) {
        return "redirect:" + mealDashboardService.delete(principal.getSeqUserId(), params, flash);
    }
}
