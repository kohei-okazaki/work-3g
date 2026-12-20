package jp.co.ha.dashboard.login.auth;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.Locale;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import jp.co.ha.business.config.PasswordConfig;
import jp.co.ha.business.db.crud.AccountRecoverySearchService;
import jp.co.ha.business.exception.DashboardErrorCode;
import jp.co.ha.business.login.LoginCheck;
import jp.co.ha.business.login.service.impl.LoginVersionServiceImpl;
import jp.co.ha.business.user.service.UserAccountService;
import jp.co.ha.common.system.SessionComponent;
import jp.co.ha.dashboard.security.DashboardAuthInfo;
import jp.co.ha.db.entity.DashboardUserInfo;

/**
 * ログイン認証の成功・失敗とセッションに記録される値を検証する。
 *
 * @version 1.0.0
 */
public class DashboardAuthenticationTest {

    /**
     * 認証済みユーザ情報からIDをセッションに保存し、TOPへ遷移することを確認する。
     *
     * @throws Exception
     *     パスワードのハッシュ化または応答の処理に失敗した場合
     */
    @Test
    void storesAuthenticatedUserIdAndRedirectsToTop() throws Exception {
        DashboardUserInfo user = new DashboardUserInfo();
        user.setSeqUserId(42L);
        user.setMailAddress("member@example.test");
        var encoder = new PasswordConfig().passwordEncoder();
        user.setPassword(encoder.encode("Example123"));
        user.setDeleteFlag(false);
        user.setPasswordExpire(LocalDate.of(2099, 1, 1));

        UserAccountService users = mock(UserAccountService.class);
        when(users.findByMailAddress(user.getMailAddress())).thenReturn(Optional.of(user));
        var accounts = mock(AccountRecoverySearchService.class);
        when(accounts.findLoginVersion(42L, user.getPassword())).thenReturn(3L);
        DashboardAuthenticationProvider provider =
                new DashboardAuthenticationProvider(users, new LoginCheck(encoder),
                        new LoginVersionServiceImpl(accounts));

        var input = UsernamePasswordAuthenticationToken.unauthenticated(
                user.getMailAddress(), "Example123");
        var authentication = provider.authenticate(input);
        var principal = assertInstanceOf(DashboardAuthInfo.class, authentication.getPrincipal());
        assertEquals(user.getMailAddress(), principal.getUsername());
        assertEquals(3L, principal.getRecoveryVersion());
        assertTrue(principal.isEnabled());
        assertTrue(principal.isCredentialsNonExpired());
        assertTrue(authentication.isAuthenticated());
        assertNull(authentication.getCredentials());

        var success = new DashboardAuthenticationSuccessHandler(new SessionComponent());
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        var session = request.getSession();
        session.setAttribute("seqUserId", 43L);
        session.setAttribute("userSettingForm", "previous");
        session.setAttribute("healthInfoForm", "previous");
        session.setAttribute("healthinfo-file-regist/43", "previous.csv");
        session.setAttribute("multiSubmitToken", "previous");
        success.onAuthenticationSuccess(request, response, authentication);

        assertNull(principal.getPassword());
        assertNull(session.getAttribute("userSettingForm"));
        assertNull(session.getAttribute("healthInfoForm"));
        assertNull(session.getAttribute("healthinfo-file-regist/43"));
        assertNull(session.getAttribute("multiSubmitToken"));

        assertEquals(42L, request.getSession().getAttribute("seqUserId"));
        assertEquals("/top", response.getRedirectedUrl());

        Authentication credentials = mock(Authentication.class);
        when(credentials.getName()).thenReturn(user.getMailAddress());
        when(credentials.getCredentials()).thenReturn("Example123", (Object) null);
        assertTrue(provider.authenticate(credentials).isAuthenticated());
        verify(credentials).getCredentials();
        var missingPassword = UsernamePasswordAuthenticationToken.unauthenticated(
                user.getMailAddress(), null);
        assertThrows(BadCredentialsException.class, () -> provider.authenticate(missingPassword));

        when(accounts.findLoginVersion(42L, user.getPassword())).thenReturn(null);
        assertThrows(BadCredentialsException.class, () -> provider.authenticate(input));

        user.setDeleteFlag(true);
        assertFalse(new DashboardAuthInfo(user, 3L).isEnabled());
        assertThrows(DisabledException.class, () -> provider.authenticate(input));
    }

    /**
     * DBの回復バージョンが変わったときに保護画面へ進まず、セッションを終了する。
     *
     * @throws Exception
     *     テストのセッションまたはリダイレクトを作成できない場合
     */
    @Test
    void invalidatesAuthenticatedSessionAfterPasswordRecovery() throws Exception {
        DashboardUserInfo user = new DashboardUserInfo();
        user.setSeqUserId(42L);
        var principal = new DashboardAuthInfo(user, 2L);
        var authentication = UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());
        var accounts = mock(AccountRecoverySearchService.class);
        when(accounts.findCurrentVersion(42L)).thenReturn(2L, 3L);
        var interceptor = new RecoveryVersionInterceptor(new LoginVersionServiceImpl(accounts));
        var request = new MockHttpServletRequest();
        request.setContextPath("/dashboard");
        var session = (MockHttpSession) request.getSession();
        session.setAttribute("seqUserId", 42L);
        var response = new MockHttpServletResponse();
        var handler = new Object();

        SecurityContextHolder.getContext().setAuthentication(authentication);
        try {
            assertTrue(interceptor.preHandle(request, response, handler));
            assertFalse(interceptor.preHandle(request, response, handler));
            assertEquals("/dashboard/login", response.getRedirectedUrl());
            assertTrue(session.isInvalid());
            assertNull(SecurityContextHolder.getContext().getAuthentication());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    /**
     * パスワード不一致に対応するメッセージをセッションに保存することを確認する。
     *
     * @throws Exception
     *     ログイン画面へのリダイレクトに失敗した場合
     */
    @Test
    void storesTheResolvedLoginErrorAndRedirectsToLogin() throws Exception {
        var messages = new StaticMessageSource();
        messages.addMessage(DashboardErrorCode.ACCOUNT_INVALID_PASSWORD.getOuterErrorCode(),
                Locale.getDefault(), "認証情報を確認してください");
        var failure = new DashboardAuthenticationFailureHandler(messages);
        var request = new MockHttpServletRequest();
        request.setContextPath("/dashboard");
        var response = new MockHttpServletResponse();

        failure.onAuthenticationFailure(request, response, new BadCredentialsException("bad"));

        assertEquals("認証情報を確認してください", request.getSession()
                .getAttribute(DashboardAuthenticationFailureHandler.LOGIN_ERROR_MESSAGE_KEY));
        assertEquals("/dashboard/login?error=true", response.getRedirectedUrl());
    }
}
