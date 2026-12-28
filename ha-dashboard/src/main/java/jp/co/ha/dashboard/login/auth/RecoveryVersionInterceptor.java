package jp.co.ha.dashboard.login.auth;

import java.time.Duration;
import java.time.Instant;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;

import jp.co.ha.business.login.service.DashboardLoginVersionService;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.dashboard.security.DashboardAuthInfo;
import jp.co.ha.dashboard.security.DashboardSession;

/**
 * 保護画面の処理前に認証本人と表示用IDの一致、絶対期限、DBの認証世代を確認する。
 *
 * @version 1.0.0
 */
public class RecoveryVersionInterceptor implements HandlerInterceptor {

    /** DB照合失敗をセッション情報なしで記録するロガー */
    private static final Logger logger = LoggerFactory
            .getLogger(RecoveryVersionInterceptor.class);

    /** DB上の最新の回復バージョンをキャッシュを介さず取得するサービス */
    private final DashboardLoginVersionService dashboardLoginVersionService;
    /** 閲覧を続けても延長しないログイン有効期間 */
    private final Duration absoluteTimeout;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param dashboardLoginVersionService
     *     DB上の最新の回復バージョンをキャッシュを介さず取得するサービス
     * @param absoluteTimeout
     *     ログインからの有効期間
     */
    public RecoveryVersionInterceptor(DashboardLoginVersionService dashboardLoginVersionService,
            @Value("${dashboard.session.absolute-timeout}") Duration absoluteTimeout) {
        this.absoluteTimeout = absoluteTimeout;
        this.dashboardLoginVersionService = dashboardLoginVersionService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
            Object handler) throws Exception {
        Authentication authentication = SecurityContextHolder.getContext()
                .getAuthentication();
        var session = request.getSession(false);
        try {
            if (authentication != null
                    && authentication.isAuthenticated()
                    && authentication
                            .getPrincipal() instanceof DashboardAuthInfo principal
                    && principal.getSeqUserId() != null
                    && principal.isWithinLifetime(Instant.now(), absoluteTimeout)
                    && session != null
                    && principal.getSeqUserId().equals(session
                            .getAttribute(
                                    DashboardAuthenticationSuccessHandler.SESSION_KEY_SEQ_USER_ID))
                    && principal.getRecoveryVersion() != null
                    && principal.getRecoveryVersion().equals(
                            dashboardLoginVersionService
                                    .findCurrentVersion(principal.getSeqUserId()))) {
                return true;
            }
        } catch (DataAccessException e) {
            logger.warn("ダッシュボードのセッション状態を照合できません", e);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            return false;
        }

        DashboardSession.logout(request, response);
        response.sendRedirect(request.getContextPath() + "/login");
        return false;
    }
}
