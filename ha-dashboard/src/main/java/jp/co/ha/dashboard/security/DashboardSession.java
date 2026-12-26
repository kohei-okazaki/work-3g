package jp.co.ha.dashboard.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.CompositeLogoutHandler;
import org.springframework.security.web.authentication.logout.CookieClearingLogoutHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;

/**
 * 認証状態を変更した際のセッション破棄を統一する。
 *
 * @version 1.0.0
 */
public final class DashboardSession {

    /** ログイン時に引き継がないパスワード再設定の確認状態 */
    public static final String RECOVERY_SESSION = "dashboardUserRecovery";

    /** セッションと認証情報の破棄後にブラウザーの識別子を削除する処理 */
    private static final CompositeLogoutHandler logoutHandler = new CompositeLogoutHandler(
            new SecurityContextLogoutHandler(), new CookieClearingLogoutHandler("JSESSIONID"));

    /** インスタンス化しない。 */
    private DashboardSession() {
    }

    /**
     * 現在のセッションと認証情報を破棄する。
     *
     * @param request
     *     処理中のリクエスト
     * @param response
     *     セッションCookieを削除するレスポンス
     */
    public static void logout(HttpServletRequest request, HttpServletResponse response) {
        logoutHandler.logout(request, response, SecurityContextHolder.getContext().getAuthentication());
    }
}
