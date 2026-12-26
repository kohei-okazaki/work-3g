package jp.co.ha.dashboard.login.auth;

import java.io.IOException;
import java.util.Locale;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.context.MessageSource;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import jp.co.ha.business.exception.DashboardErrorCode;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;

/**
 * 健康管理ダッシュボード認証失敗時のハンドラークラス
 *
 * @version 1.0.0
 */
@Component
public class DashboardAuthenticationFailureHandler
        implements AuthenticationFailureHandler {

    /** 入力や例外本文を含めずに認証結果を記録する。 */
    private static final Logger logger = LoggerFactory.getLogger(DashboardAuthenticationFailureHandler.class);

    /** エラーメッセージキー */
    public static final String LOGIN_ERROR_MESSAGE_KEY = "loginErrorMessage";

    /** ログイン失敗時のエラーコードを画面表示用の文言に解決するメッセージソース */
    private final MessageSource messageSource;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param messageSource
     *     ログイン失敗時のエラーコードを画面表示用の文言に解決するメッセージソース
     */
    public DashboardAuthenticationFailureHandler(MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request,
            HttpServletResponse response, AuthenticationException exception)
            throws IOException, ServletException {

        logger.warn("event=dashboard_login result=failure");
        DashboardErrorCode errorCode = DashboardErrorCode.DASHBOARD_USER_INVALID_PASSWORD;
        String errorMessage = messageSource.getMessage(errorCode.getOuterErrorCode(),
                null, Locale.getDefault());
        request.getSession().setAttribute(LOGIN_ERROR_MESSAGE_KEY, errorMessage);

        response.sendRedirect(request.getContextPath() + "/login?error=true");
    }
}
