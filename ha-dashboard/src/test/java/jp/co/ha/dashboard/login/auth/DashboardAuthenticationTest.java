package jp.co.ha.dashboard.login.auth;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.ObjectStreamClass;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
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
import jp.co.ha.business.db.crud.DashboardUserRecoverySearchService;
import jp.co.ha.business.exception.DashboardErrorCode;
import jp.co.ha.business.login.DashboardLoginCheck;
import jp.co.ha.business.user.service.DashboardAuthenticationAttemptService;
import jp.co.ha.business.login.service.impl.DashboardLoginVersionServiceImpl;
import jp.co.ha.business.user.service.DashboardUserService;
import jp.co.ha.common.system.SessionComponent;
import jp.co.ha.dashboard.security.DashboardAuthInfo;
import jp.co.ha.dashboard.security.DashboardSession;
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

        DashboardUserService users = mock(DashboardUserService.class);
        when(users.findByMailAddress(user.getMailAddress())).thenReturn(Optional.of(user));
        var dashboardUserRecoverySearchService = mock(DashboardUserRecoverySearchService.class);
        when(dashboardUserRecoverySearchService.findLoginVersion(42L, user.getPassword(), user.getMailAddress())).thenReturn(3L);
        var attempts = mock(DashboardAuthenticationAttemptService.class);
        var window = LocalDateTime.now();
        when(attempts.reserveLogin(user.getMailAddress(), "unknown")).thenReturn(Optional.of(window));
        DashboardAuthenticationProvider provider =
                new DashboardAuthenticationProvider(users, new DashboardLoginCheck(encoder),
                        new DashboardLoginVersionServiceImpl(dashboardUserRecoverySearchService), attempts);

        var input = UsernamePasswordAuthenticationToken.unauthenticated(
                user.getMailAddress(), "Example123");
        var authentication = provider.authenticate(input);
        var principal = assertInstanceOf(DashboardAuthInfo.class, authentication.getPrincipal());
        assertEquals("42", principal.getUsername());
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
        session.setAttribute(DashboardSession.RECOVERY_SESSION, "previous");
        session.setAttribute("userSettingForm", "previous");
        session.setAttribute("healthInfoForm", "previous");
        session.setAttribute("healthinfo-file-regist/43", "previous.csv");
        session.setAttribute("multiSubmitToken.HEALTH_INFO_CONFIRM", "previous");
        session.setAttribute("multiSubmitToken.DASHBOARD_USER_SETTING_CONFIRM", "previous");
        success.onAuthenticationSuccess(request, response, authentication);

        assertNull(principal.getPassword());
        assertNull(session.getAttribute(DashboardSession.RECOVERY_SESSION));
        assertNull(session.getAttribute("userSettingForm"));
        assertNull(session.getAttribute("healthInfoForm"));
        assertNull(session.getAttribute("healthinfo-file-regist/43"));
        assertNull(session.getAttribute("multiSubmitToken.HEALTH_INFO_CONFIRM"));
        assertNull(session.getAttribute("multiSubmitToken.DASHBOARD_USER_SETTING_CONFIRM"));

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

        when(dashboardUserRecoverySearchService.findLoginVersion(42L, user.getPassword(), user.getMailAddress())).thenReturn(null);
        assertThrows(BadCredentialsException.class, () -> provider.authenticate(input));

        assertEquals(List.of("authenticatedAt", "recoveryVersion", "seqUserId"),
                Arrays.stream(ObjectStreamClass.lookup(DashboardAuthInfo.class).getFields())
                        .map(field -> field.getName()).sorted().toList());
        user.setDeleteFlag(true);
        assertThrows(DisabledException.class, () -> provider.authenticate(input));
        verify(attempts, times(2)).releaseLogin(user.getMailAddress(), "unknown", window);
        when(attempts.reserveLogin(anyString(), anyString())).thenReturn(Optional.empty());
        clearInvocations(users, dashboardUserRecoverySearchService);
        assertThrows(BadCredentialsException.class, () -> provider.authenticate(input));
        verifyNoInteractions(users, dashboardUserRecoverySearchService);
    }

    /**
     * DBの回復バージョンが変わったときに保護画面へ進まず、セッションを終了する。
     *
     * @throws Exception
     *     テストのセッションまたはリダイレクトを作成できない場合
     */
    @Test
    void invalidatesAuthenticatedSessionAfterPasswordRecovery() throws Exception {
        var principal = new DashboardAuthInfo(42L, 2L, Instant.now());
        var authentication = UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());
        var dashboardUserRecoverySearchService = mock(DashboardUserRecoverySearchService.class);
        when(dashboardUserRecoverySearchService.findCurrentVersion(42L)).thenReturn(2L, 3L);
        var interceptor = new RecoveryVersionInterceptor(new DashboardLoginVersionServiceImpl(dashboardUserRecoverySearchService),
                Duration.ofHours(8));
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
        messages.addMessage(DashboardErrorCode.DASHBOARD_USER_INVALID_PASSWORD.getOuterErrorCode(),
                Locale.getDefault(), "認証情報を確認してください");
        var failure = new DashboardAuthenticationFailureHandler(messages);
        var request = new MockHttpServletRequest();
        request.setContextPath("/dashboard");
        var response = new MockHttpServletResponse();

        failure.onAuthenticationFailure(request, response, new BadCredentialsException("bad"));
        assertEquals("認証情報を確認してください", request.getSession()
                .getAttribute(DashboardAuthenticationFailureHandler.LOGIN_ERROR_MESSAGE_KEY));
        assertEquals("/dashboard/login?error=true", response.getRedirectedUrl());

        response = new MockHttpServletResponse();
        failure.onAuthenticationFailure(request, response, new DisabledException("disabled"));

        assertEquals("認証情報を確認してください", request.getSession()
                .getAttribute(DashboardAuthenticationFailureHandler.LOGIN_ERROR_MESSAGE_KEY));
        assertEquals("/dashboard/login?error=true", response.getRedirectedUrl());
    }
    /**
     * 操作継続中も絶対期限に達した時点でセッションを破棄し、旧形式も拒否する。
     *
     * @throws Exception
     *     セッションを検査できない場合
     */
    @Test
    void expiresActiveSessionsAtTheAbsoluteDeadline() throws Exception {
        var lifetime = Duration.ofHours(8);
        var start = Instant.now().minus(lifetime);
        var principal = new DashboardAuthInfo(42L, 2L, start);
        assertTrue(principal.isWithinLifetime(start.plus(lifetime).minusNanos(1), lifetime));
        assertFalse(principal.isWithinLifetime(start.plus(lifetime), lifetime));
        assertFalse(new DashboardAuthInfo(42L, 2L, null).isWithinLifetime(start, lifetime));
        var dashboardUserRecoverySearchService = mock(DashboardUserRecoverySearchService.class);
        var interceptor = new RecoveryVersionInterceptor(new DashboardLoginVersionServiceImpl(dashboardUserRecoverySearchService), lifetime);
        var request = new MockHttpServletRequest();
        var session = (MockHttpSession) request.getSession();
        session.setAttribute("seqUserId", 42L);
        var response = new MockHttpServletResponse();
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken
                .authenticated(principal, null, principal.getAuthorities()));
        try {
            assertFalse(interceptor.preHandle(request, response, new Object()));
            assertEquals("/login", response.getRedirectedUrl());
            assertTrue(session.isInvalid());
            assertNull(SecurityContextHolder.getContext().getAuthentication());
            assertEquals(0, response.getCookie("JSESSIONID").getMaxAge());
            verifyNoInteractions(dashboardUserRecoverySearchService);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
