package jp.co.ha.dashboard.login.auth;

import static jp.co.ha.business.exception.DashboardErrorCode.ACCOUNT_DELETE;
import static jp.co.ha.business.exception.DashboardErrorCode.ACCOUNT_EXIST;
import static jp.co.ha.business.exception.DashboardErrorCode.ACCOUNT_EXPIRED;
import static jp.co.ha.business.exception.DashboardErrorCode.ACCOUNT_INVALID_PASSWORD;

import java.time.Instant;
import java.util.Optional;

import org.springframework.dao.DataAccessException;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.CredentialsExpiredException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetails;
import org.springframework.stereotype.Component;
import org.springframework.transaction.TransactionException;

import jp.co.ha.business.exception.DashboardErrorCode;
import jp.co.ha.business.login.LoginCheck;
import jp.co.ha.business.login.LoginCheckResult;
import jp.co.ha.business.login.service.LoginVersionService;
import jp.co.ha.business.user.service.AuthenticationAttemptService;
import jp.co.ha.business.user.service.UserAccountService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.dashboard.security.DashboardAuthInfo;
import jp.co.ha.db.entity.DashboardUserInfo;

/**
 * 健康管理ダッシュボード認証Provider
 *
 * @version 1.0.0
 */
@Component
public class DashboardAuthenticationProvider implements AuthenticationProvider {

    /** メールアドレスによる利用者の検索とログイン状態の検証を行うコンポーネント */
    private final UserAccountService userAccountService;
    /** パスワードとアカウント状態の判定 */
    private final LoginCheck loginCheck;

    /** パスワードとメールアドレスを再照合し認証世代を取得するサービス */
    private final LoginVersionService loginVersionService;

    /** 共有DBの試行制限 */
    private final AuthenticationAttemptService authenticationAttemptService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param userAccountService
     *     メールアドレスによる利用者の検索とログイン状態の検証を行うコンポーネント
     * @param loginCheck
     *     パスワードとアカウント状態の判定
     * @param loginVersionService
     *     パスワードとメールアドレスを再照合し認証世代を取得するサービス
     * @param authenticationAttemptService
     *     ログイン試行の予約と成功時の返却
     */
    public DashboardAuthenticationProvider(UserAccountService userAccountService, LoginCheck loginCheck,
            LoginVersionService loginVersionService, AuthenticationAttemptService authenticationAttemptService) {
        this.authenticationAttemptService = authenticationAttemptService;
        this.userAccountService = userAccountService;
        this.loginCheck = loginCheck;
        this.loginVersionService = loginVersionService;
    }

    @Override
    public Authentication authenticate(Authentication authentication)
            throws AuthenticationException {

        String mailAddress = authentication.getName();
        Object credentials = authentication.getCredentials();
        String password = credentials == null ? "" : credentials.toString();

        String source = authentication.getDetails() instanceof WebAuthenticationDetails details
                && details.getRemoteAddress() != null ? details.getRemoteAddress() : "unknown";
        try {
            var window = authenticationAttemptService.reserveLogin(mailAddress, source)
                    .orElseThrow(() -> new BadCredentialsException("ログイン試行制限"));
            Optional<DashboardUserInfo> user = userAccountService.findByMailAddress(mailAddress);
            LoginCheckResult checkResult = loginCheck.check(user, password);
            if (checkResult.hasError()) {
                throw toAuthenticationException(checkResult.getErrorCode());
            }

            DashboardUserInfo authenticated = user.get();
            Long recoveryVersion = loginVersionService.findLoginVersion(
                    authenticated.getSeqUserId(), authenticated.getPassword(), mailAddress);
            if (recoveryVersion == null) {
                throw toAuthenticationException(ACCOUNT_INVALID_PASSWORD);
            }
            authenticationAttemptService.releaseLogin(mailAddress, source, window);
            DashboardAuthInfo principal = new DashboardAuthInfo(authenticated.getSeqUserId(),
                    recoveryVersion, Instant.now());
            return new UsernamePasswordAuthenticationToken(principal, null,
                    principal.getAuthorities());
        } catch (@SuppressWarnings("unused") DataAccessException | TransactionException | BaseException e) {
            throw new AuthenticationServiceException("ログイン状態を確認できません");
        }
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class
                .isAssignableFrom(authentication);
    }

    /**
     * 認証エラー時のエラーコードから例外クラスを返却する
     *
     * @param errorCode
     *     エラーコード
     * @return エラーコードに対応する認証例外
     */
    private AuthenticationException toAuthenticationException(
            DashboardErrorCode errorCode) {

        if (ACCOUNT_EXIST == errorCode) {
            return new UsernameNotFoundException(errorCode.getValue());
        } else if (ACCOUNT_INVALID_PASSWORD == errorCode) {
            return new BadCredentialsException(errorCode.getValue());
        } else if (ACCOUNT_DELETE == errorCode) {
            return new DisabledException(errorCode.getValue());
        } else if (ACCOUNT_EXPIRED == errorCode) {
            return new CredentialsExpiredException(errorCode.getValue());
        }
        return new AuthenticationServiceException(errorCode.getValue());
    }

}
