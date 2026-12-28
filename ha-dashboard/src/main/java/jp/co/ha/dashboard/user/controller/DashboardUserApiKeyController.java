package jp.co.ha.dashboard.user.controller;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import jp.co.ha.common.web.controller.BaseWebController;
import jp.co.ha.dashboard.security.DashboardAuthInfo;
import jp.co.ha.dashboard.security.MultiSubmitToken;
import jp.co.ha.dashboard.user.service.DashboardUserApiKeyService;
import jp.co.ha.dashboard.view.DashboardView;

/**
 * ログイン本人の健康情報APIキーを管理する画面。
 *
 * @version 1.0.0
 */
@Controller
@RequestMapping("/accountsetting/api-key")
public class DashboardUserApiKeyController implements BaseWebController {

    /** 本人確認と操作結果の表示 */
    private final DashboardUserApiKeyService dashboardUserApiKeyService;

    /**
     * 本人専用の操作を受け付ける。
     *
     * @param dashboardUserApiKeyService
     *     キー管理画面の処理
     */
    DashboardUserApiKeyController(DashboardUserApiKeyService dashboardUserApiKeyService) {
        this.dashboardUserApiKeyService = dashboardUserApiKeyService;
    }

    /**
     * キーを取得せず、操作フォームだけを表示する。
     *
     * @param model
     *     画面モデル
     * @return 管理画面
     */
    @GetMapping
    @MultiSubmitToken(DashboardView.DASHBOARD_USER_API_KEY)
    public String input(Model model) {
        return getView(model, DashboardView.DASHBOARD_USER_API_KEY);
    }

    /**
     * 操作対象と認証世代はログイン情報だけから決定する。
     *
     * @param principal
     *     認証された本人
     * @param currentPassword
     *     本人確認用の入力
     * @param operation
     *     選択した操作
     * @param model
     *     今回の応答だけに使用する表示内容
     * @param response
     *     キャッシュを禁止する応答
     * @return 操作結果画面
     */
    @PostMapping
    @MultiSubmitToken(value = DashboardView.DASHBOARD_USER_API_KEY, check = true)
    public String update(@AuthenticationPrincipal DashboardAuthInfo principal,
            @RequestParam("currentPassword") String currentPassword,
            @RequestParam("operation") String operation, Model model, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        dashboardUserApiKeyService.update(principal, currentPassword, operation, model);
        return getView(model, DashboardView.DASHBOARD_USER_API_KEY);
    }
}
