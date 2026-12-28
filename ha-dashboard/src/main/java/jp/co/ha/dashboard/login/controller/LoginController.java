package jp.co.ha.dashboard.login.controller;

import static jp.co.ha.dashboard.view.DashboardView.LOGIN;
import static jp.co.ha.dashboard.view.DashboardView.TOP;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;

import jp.co.ha.common.web.controller.BaseWebController;
import jp.co.ha.dashboard.login.auth.DashboardAuthenticationFailureHandler;
import jp.co.ha.dashboard.login.form.LoginForm;
import jp.co.ha.dashboard.login.service.LoginService;
import jp.co.ha.dashboard.security.DashboardAuthInfo;
import jp.co.ha.dashboard.security.NonAuth;

/**
 * 健康管理_ログイン画面コントローラ
 *
 * @version 1.0.0
 */
@Controller
public class LoginController implements BaseWebController {

    /** 登録状況とグラフの表示 */
    private final LoginService loginService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param loginService
     *     登録状況とグラフの表示
     */
    LoginController(LoginService loginService) {
        this.loginService = loginService;
    }

    /**
     * Formを返す
     *
     * @return メールアドレスとパスワードを入力するログインフォーム
     */
    @ModelAttribute("loginForm")
    public LoginForm setUpForm() {
        return new LoginForm();
    }

    /**
     * ログイン画面
     *
     * @param model
     *     画面の表示に必要な属性を設定するモデル
     * @param request
     *     セッションに保存されたログインエラーを取得する HTTP リクエスト
     * @return ログイン画面
     */
    @NonAuth
    @GetMapping("login")
    public String index(Model model, HttpServletRequest request) {

        model.addAttribute("dashboardUserUpdated", "true".equals(request.getParameter("updated")));
        model.addAttribute("isLogout", request.getParameter("isLogout"));
        HttpSession session = request.getSession(false);
        if (session != null) {
            Object errorMessage = session.getAttribute(
                    DashboardAuthenticationFailureHandler.LOGIN_ERROR_MESSAGE_KEY);
            if (errorMessage != null) {
                model.addAttribute("errorMessage", errorMessage);
                session.removeAttribute(
                        DashboardAuthenticationFailureHandler.LOGIN_ERROR_MESSAGE_KEY);
            }
        }

        return getView(LOGIN);
    }

    /**
     * TOP画面
     *
     * @param model
     *     画面の表示に必要な属性を設定するモデル
     * @param request
     *     認証情報を取得する HTTP リクエスト
     * @return TOP画面
     */
    @GetMapping("/top")
    public String top(Model model, HttpServletRequest request) {
        loginService.populate(DashboardAuthInfo.requireSeqUserId(request), model,
                request.getParameter("period"), request.getParameter("from"), request.getParameter("to"));
        return getView(model, TOP);
    }
}
