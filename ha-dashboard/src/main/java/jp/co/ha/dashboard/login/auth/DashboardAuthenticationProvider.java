package jp.co.ha.dashboard.login.auth;

import static jp.co.ha.business.exception.DashboardErrorCode.ACCOUNT_DELETE;
import static jp.co.ha.business.exception.DashboardErrorCode.ACCOUNT_EXIST;
import static jp.co.ha.business.exception.DashboardErrorCode.ACCOUNT_EXPIRED;
import static jp.co.ha.business.exception.DashboardErrorCode.ACCOUNT_INVALID_PASSWORD;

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
import org.springframework.stereotype.Component;

import jp.co.ha.business.exception.DashboardErrorCode;
import jp.co.ha.business.login.LoginCheck;
import jp.co.ha.business.login.LoginCheckResult;
import jp.co.ha.business.login.service.LoginVersionService;
import jp.co.ha.business.user.service.UserAccountService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.dashboard.security.DashboardAuthInfo;
import jp.co.ha.db.entity.User;

/**
 * 健康管理ダッシュボード認証Provider
 *
 * @version 1.0.0
 */
@Component
public class DashboardAuthenticationProvider implements AuthenticationProvider {

    /** メールアドレスによる利用者の検索とログイン状態の検証を行うコンポーネント */
    private final UserAccountService userComponent;
    /** パスワードとアカウント状態の判定 */
    private final LoginCheck loginCheck;

    /** 認証中にパスワードが更新されていない場合に回復バージョンを取得するサービス */
    private final LoginVersionService accountRecoverySearchService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param userComponent
     *     メールアドレスによる利用者の検索とログイン状態の検証を行うコンポーネント
     * @param loginCheck
     *     パスワードとアカウント状態の判定
     * @param accountRecoverySearchService
     *     認証中にパスワードが更新されていない場合に回復バージョンを取得するサービス
     */
    public DashboardAuthenticationProvider(UserAccountService userComponent, LoginCheck loginCheck,
            LoginVersionService accountRecoverySearchService) {
        this.userComponent = userComponent;
        this.loginCheck = loginCheck;
        this.accountRecoverySearchService = accountRecoverySearchService;
    }

    @Override
    public Authentication authenticate(Authentication authentication)
            throws AuthenticationException {

        String mailAddress = authentication.getName();
        Object credentials = authentication.getCredentials();
        String password = credentials == null ? "" : credentials.toString();

        try {
            Optional<User> user = userComponent.findByMailAddress(mailAddress);
            LoginCheckResult checkResult = loginCheck.check(user, password);
            if (checkResult.hasError()) {
                throw toAuthenticationException(checkResult.getErrorCode());
            }

            User authenticated = user.get();
            Long recoveryVersion = accountRecoverySearchService.findLoginVersion(
                    authenticated.getSeqUserId(), authenticated.getPassword());
            if (recoveryVersion == null) {
                throw toAuthenticationException(ACCOUNT_INVALID_PASSWORD);
            }
            DashboardAuthInfo principal = new DashboardAuthInfo(authenticated,
                    recoveryVersion);
            return new UsernamePasswordAuthenticationToken(principal, null,
                    principal.getAuthorities());
        } catch (@SuppressWarnings("unused") DataAccessException e) {
            throw new AuthenticationServiceException("ログイン状態を確認できません");
        } catch (BaseException e) {
            throw new AuthenticationServiceException(e.getMessage(), e);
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
