package jp.co.ha.dashboard.login.auth;

import static jp.co.ha.business.exception.DashboardErrorCode.DASHBOARD_USER_DELETE;
import static jp.co.ha.business.exception.DashboardErrorCode.DASHBOARD_USER_EXIST;
import static jp.co.ha.business.exception.DashboardErrorCode.DASHBOARD_USER_EXPIRED;
import static jp.co.ha.business.exception.DashboardErrorCode.DASHBOARD_USER_INVALID_PASSWORD;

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
import jp.co.ha.business.login.DashboardLoginCheck;
import jp.co.ha.business.login.DashboardLoginCheckResult;
import jp.co.ha.business.login.service.DashboardLoginVersionService;
import jp.co.ha.business.user.service.DashboardAuthenticationAttemptService;
import jp.co.ha.business.user.service.DashboardUserService;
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
    private final DashboardUserService dashboardUserService;
    /** パスワードと一般利用者状態の判定 */
    private final DashboardLoginCheck dashboardLoginCheck;

    /** パスワードとメールアドレスを再照合し認証世代を取得するサービス */
    private final DashboardLoginVersionService dashboardLoginVersionService;

    /** 共有DBの試行制限 */
    private final DashboardAuthenticationAttemptService dashboardAuthenticationAttemptService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param dashboardUserService
     *     メールアドレスによる利用者の検索とログイン状態の検証を行うコンポーネント
     * @param dashboardLoginCheck
     *     パスワードと一般利用者状態の判定
     * @param dashboardLoginVersionService
     *     パスワードとメールアドレスを再照合し認証世代を取得するサービス
     * @param dashboardAuthenticationAttemptService
     *     ログイン試行の予約と成功時の返却
     */
    public DashboardAuthenticationProvider(DashboardUserService dashboardUserService,
            DashboardLoginCheck dashboardLoginCheck,
            DashboardLoginVersionService dashboardLoginVersionService,
            DashboardAuthenticationAttemptService dashboardAuthenticationAttemptService) {
        this.dashboardAuthenticationAttemptService = dashboardAuthenticationAttemptService;
        this.dashboardUserService = dashboardUserService;
        this.dashboardLoginCheck = dashboardLoginCheck;
        this.dashboardLoginVersionService = dashboardLoginVersionService;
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
            var window = dashboardAuthenticationAttemptService.reserveLogin(mailAddress, source)
                    .orElseThrow(() -> new BadCredentialsException("ログイン試行制限"));
            Optional<DashboardUserInfo> user = dashboardUserService.findByMailAddress(mailAddress);
            DashboardLoginCheckResult checkResult = dashboardLoginCheck.check(user, password);
            if (checkResult.hasError()) {
                throw toAuthenticationException(checkResult.getErrorCode());
            }

            DashboardUserInfo authenticated = user.get();
            Long recoveryVersion = dashboardLoginVersionService.findLoginVersion(
                    authenticated.getSeqUserId(), authenticated.getPassword(), mailAddress);
            if (recoveryVersion == null) {
                throw toAuthenticationException(DASHBOARD_USER_INVALID_PASSWORD);
            }
            dashboardAuthenticationAttemptService.releaseLogin(mailAddress, source, window);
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

        if (DASHBOARD_USER_EXIST == errorCode) {
            return new UsernameNotFoundException(errorCode.getValue());
        } else if (DASHBOARD_USER_INVALID_PASSWORD == errorCode) {
            return new BadCredentialsException(errorCode.getValue());
        } else if (DASHBOARD_USER_DELETE == errorCode) {
            return new DisabledException(errorCode.getValue());
        } else if (DASHBOARD_USER_EXPIRED == errorCode) {
            return new CredentialsExpiredException(errorCode.getValue());
        }
        return new AuthenticationServiceException(errorCode.getValue());
    }

}
