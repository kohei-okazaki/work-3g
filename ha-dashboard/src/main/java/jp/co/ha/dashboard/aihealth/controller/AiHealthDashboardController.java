package jp.co.ha.dashboard.aihealth.controller;

import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jp.co.ha.business.exception.DashboardErrorCode;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.web.controller.BaseWebController;
import jp.co.ha.dashboard.aihealth.form.AiHealthRunForm;
import jp.co.ha.dashboard.aihealth.form.AiHealthSettingsForm;
import jp.co.ha.dashboard.aihealth.service.AiHealthDashboardService;
import jp.co.ha.dashboard.security.DashboardAuthInfo;
import jp.co.ha.dashboard.security.MultiSubmitToken;
import jp.co.ha.dashboard.view.DashboardView;

/**
 * 本人のAI健康分析と利用設定を受け付け、更新後は必ず照会に戻す。
 *
 * @version 1.0.0
 */
@Controller
@RequestMapping("/ai-health")
public class AiHealthDashboardController implements BaseWebController {

    /** 分析と履歴の画面処理 */
    private final AiHealthDashboardService aiHealthDashboardService;

    /**
     * 画面用のサービスを受け取る。
     *
     * @param aiHealthDashboardService
     *     AI健康分析の画面処理
     */
    AiHealthDashboardController(AiHealthDashboardService aiHealthDashboardService) {
        this.aiHealthDashboardService = aiHealthDashboardService;
    }

    /**
     * 分析期間を選択し、実行前の確認と最新結果を表示する。
     *
     * @param request
     *     認証済みのリクエスト
     * @param days
     *     週間は7、月間は30
     * @param model
     *     画面の表示先
     * @return 分析画面
     */
    @GetMapping
    @MultiSubmitToken(DashboardView.AI_HEALTH)
    public String index(HttpServletRequest request, @RequestParam(name = "days", defaultValue = "7") String days,
            Model model) {
        aiHealthDashboardService.index(DashboardAuthInfo.requireSeqUserId(request), days, model);
        return getView(model, DashboardView.AI_HEALTH);
    }

    /**
     * 確認した期間だけを実行し、再読込による再送を防ぐ。
     *
     * @param request
     *     認証済みのリクエスト
     * @param form
     *     確認した条件
     * @param result
     *     入力の形式検査結果
     * @param flash
     *     再表示時の案内
     * @return 結果または案内の表示先
     */
    @PostMapping("/run")
    @MultiSubmitToken(value = DashboardView.AI_HEALTH, check = true)
    public String run(HttpServletRequest request, @ModelAttribute AiHealthRunForm form, BindingResult result,
            RedirectAttributes flash) {
        long seqUserId = DashboardAuthInfo.requireSeqUserId(request);
        if (result.hasErrors() || !form.valid()) {
            flash.addFlashAttribute("problem", "対象期間と実行の確認欄を確認してください。");
            return redirectView(DashboardView.AI_HEALTH);
        }
        return aiHealthDashboardService.run(seqUserId, form, flash);
    }

    /**
     * 本人の履歴を検索する。
     *
     * @param request
     *     認証済みのリクエスト
     * @param params
     *     分析区分と対象末日の範囲、ページ
     * @param model
     *     画面の表示先
     * @return 履歴一覧
     */
    @GetMapping("/history")
    public String history(HttpServletRequest request, @RequestParam Map<String, String> params, Model model) {
        aiHealthDashboardService.history(DashboardAuthInfo.requireSeqUserId(request), params, model);
        return getView(model, DashboardView.AI_HEALTH_HISTORY);
    }

    /**
     * 保存した本人の結果または処理状態を表示する。
     *
     * @param request
     *     認証済みのリクエスト
     * @param analysisId
     *     分析ID
     * @param model
     *     画面の表示先
     * @return 履歴詳細
     */
    @GetMapping("/history/{analysisId}")
    public String detail(HttpServletRequest request, @PathVariable("analysisId") long analysisId, Model model) {
        aiHealthDashboardService.detail(DashboardAuthInfo.requireSeqUserId(request), analysisId, model);
        model.addAttribute("analysisId", analysisId);
        return getView(model, DashboardView.AI_HEALTH_DETAIL);
    }

    /**
     * 同一操作の再送では新たな確認トークンを発行せず、保存済みの結果へ案内する。
     *
     * @param failure
     *     インターセプターでの照合結果
     * @param flash
     *     再表示時の案内
     * @return 実行を伴わない履歴の表示先
     * @throws SystemException
     *     多重送信以外の障害の場合
     */
    @ExceptionHandler(SystemException.class)
    public String duplicate(SystemException failure, RedirectAttributes flash) throws SystemException {
        if (failure.getErrorCode() != DashboardErrorCode.MULTI_SUBMIT_ERROR) {
            throw failure;
        }
        flash.addFlashAttribute("problem", "処理中か、確認画面の有効期限が切れています。再送せず、履歴や利用設定を確認してください。");
        return redirectView(DashboardView.AI_HEALTH_HISTORY);
    }

    /**
     * 現行文面と本人の同意・定期設定を表示する。
     *
     * @param request
     *     認証済みのリクエスト
     * @param model
     *     画面の表示先
     * @return 利用設定
     */
    @GetMapping("/settings")
    @MultiSubmitToken(DashboardView.AI_HEALTH_SETTINGS)
    public String settings(HttpServletRequest request, Model model) {
        aiHealthDashboardService.settings(DashboardAuthInfo.requireSeqUserId(request), model);
        return getView(model, DashboardView.AI_HEALTH_SETTINGS);
    }

    /**
     * 表示した同意状態に対する変更を受け付ける。
     *
     * @param request
     *     認証済みのリクエスト
     * @param form
     *     本人が選んだ変更内容
     * @param result
     *     入力の形式検査結果
     * @param flash
     *     再表示時の案内
     * @return 利用設定の再表示先
     */
    @PostMapping("/settings")
    @MultiSubmitToken(value = DashboardView.AI_HEALTH_SETTINGS, check = true)
    public String change(HttpServletRequest request, @ModelAttribute AiHealthSettingsForm form, BindingResult result,
            RedirectAttributes flash) {
        long seqUserId = DashboardAuthInfo.requireSeqUserId(request);
        if (result.hasErrors() || form.generation() == null || form.operation() == null) {
            flash.addFlashAttribute("problem", "現在の利用設定を確認してください。");
        } else {
            aiHealthDashboardService.change(seqUserId, form, flash);
        }
        return redirectView(DashboardView.AI_HEALTH_SETTINGS);
    }
}
