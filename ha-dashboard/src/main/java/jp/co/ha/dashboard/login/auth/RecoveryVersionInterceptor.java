package jp.co.ha.dashboard.login.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.dao.DataAccessException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.servlet.HandlerInterceptor;

import jp.co.ha.business.db.crud.read.AccountRecoverySearchService;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;

/**
 * 保護された画面を実行する前にログインセッションとDBの回復バージョンを照合する。
 *
 * @version 1.0.0
 */
public class RecoveryVersionInterceptor implements HandlerInterceptor {

    /** DB照合失敗をセッション情報なしで記録するロガー */
    private static final Logger LOG = LoggerFactory
            .getLogger(RecoveryVersionInterceptor.class);

    /** DB上の最新の回復バージョンをキャッシュを介さず取得するサービス */
    private final AccountRecoverySearchService accountRecoverySearchService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param accountRecoverySearchService
     *     DB上の最新の回復バージョンをキャッシュを介さず取得するサービス
     */
    public RecoveryVersionInterceptor(AccountRecoverySearchService accountRecoverySearchService) {
        this.accountRecoverySearchService = accountRecoverySearchService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
            Object handler)
            throws Exception {
        Authentication authentication = SecurityContextHolder.getContext()
                .getAuthentication();
        try {
            if (authentication != null
                    && authentication
                            .getPrincipal() instanceof DashboardAuthInfo principal
                    && principal.getRecoveryVersion() != null
                    && principal.getRecoveryVersion().equals(
                            accountRecoverySearchService.findCurrentVersion(principal.getSeqUserId()))) {
                return true;
            }
        } catch (DataAccessException e) {
            LOG.warn("ダッシュボードのセッション状態を照合できません", e);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            return false;
        }

        new SecurityContextLogoutHandler().logout(request, response, authentication);
        response.sendRedirect(request.getContextPath() + "/login");
        return false;
    }
}
