package jp.co.ha.dashboard.login.auth;

import static jp.co.ha.business.exception.DashboardErrorCode.ACCOUNT_DELETE;
import static jp.co.ha.business.exception.DashboardErrorCode.ACCOUNT_EXIST;
import static jp.co.ha.business.exception.DashboardErrorCode.ACCOUNT_EXPIRED;
import static jp.co.ha.business.exception.DashboardErrorCode.ACCOUNT_ILLEGAL;
import static jp.co.ha.business.exception.DashboardErrorCode.ACCOUNT_INVALID_PASSWORD;

import java.io.IOException;
import java.util.Locale;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.context.MessageSource;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.CredentialsExpiredException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import jp.co.ha.business.exception.DashboardErrorCode;

/**
 * 健康管理ダッシュボード認証失敗時のハンドラークラス
 *
 * @version 1.0.0
 */
@Component
public class DashboardAuthenticationFailureHandler
        implements AuthenticationFailureHandler {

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

        DashboardErrorCode errorCode = resolveErrorCode(exception);
        String errorMessage = messageSource.getMessage(errorCode.getOuterErrorCode(),
                null, Locale.getDefault());
        request.getSession().setAttribute(LOGIN_ERROR_MESSAGE_KEY, errorMessage);

        response.sendRedirect(request.getContextPath() + "/login?error=true");
    }

    /**
     * エラーコードの解析
     *
     * @param exception
     *     ログイン失敗時に認証処理から渡された例外
     * @return ログイン画面に表示するメッセージを選択するためのエラーコード
     */
    private DashboardErrorCode resolveErrorCode(AuthenticationException exception) {
        if (exception instanceof UsernameNotFoundException) {
            return ACCOUNT_EXIST;
        } else if (exception instanceof BadCredentialsException) {
            return ACCOUNT_INVALID_PASSWORD;
        } else if (exception instanceof DisabledException) {
            return ACCOUNT_DELETE;
        } else if (exception instanceof CredentialsExpiredException) {
            return ACCOUNT_EXPIRED;
        }
        return ACCOUNT_ILLEGAL;
    }

}
