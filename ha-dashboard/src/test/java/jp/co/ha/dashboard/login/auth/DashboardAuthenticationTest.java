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
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;

import jp.co.ha.business.component.UserComponent;
import jp.co.ha.business.exception.DashboardErrorCode;
import jp.co.ha.common.io.encodeanddecode.Sha256HashEncoder;
import jp.co.ha.common.system.SessionComponent;
import jp.co.ha.db.entity.User;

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
        User user = new User();
        user.setSeqUserId(42L);
        user.setMailAddress("member@example.test");
        user.setPassword(new Sha256HashEncoder().encode("Example123", user.getMailAddress()));
        user.setDeleteFlag(false);
        user.setPasswordExpire(LocalDate.of(2099, 1, 1));

        UserComponent users = mock(UserComponent.class);
        when(users.findByMailAddress(user.getMailAddress())).thenReturn(Optional.of(user));
        DashboardAuthenticationProvider provider = new DashboardAuthenticationProvider();
        ReflectionTestUtils.setField(provider, "userComponent", users);

        var input = UsernamePasswordAuthenticationToken.unauthenticated(
                user.getMailAddress(), "Example123");
        var authentication = provider.authenticate(input);
        var principal = assertInstanceOf(DashboardAuthInfo.class, authentication.getPrincipal());
        assertEquals(user.getMailAddress(), principal.getUsername());
        assertTrue(principal.isEnabled());
        assertTrue(principal.isCredentialsNonExpired());
        assertTrue(authentication.isAuthenticated());
        assertNull(authentication.getCredentials());

        var success = new DashboardAuthenticationSuccessHandler();
        ReflectionTestUtils.setField(success, "sessionComponent", new SessionComponent());
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        success.onAuthenticationSuccess(request, response, authentication);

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

        user.setDeleteFlag(true);
        assertFalse(new DashboardAuthInfo(user).isEnabled());
        assertThrows(DisabledException.class, () -> provider.authenticate(input));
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
        var failure = new DashboardAuthenticationFailureHandler();
        ReflectionTestUtils.setField(failure, "messageSource", messages);
        var request = new MockHttpServletRequest();
        request.setContextPath("/dashboard");
        var response = new MockHttpServletResponse();

        failure.onAuthenticationFailure(request, response, new BadCredentialsException("bad"));

        assertEquals("認証情報を確認してください", request.getSession()
                .getAttribute(DashboardAuthenticationFailureHandler.LOGIN_ERROR_MESSAGE_KEY));
        assertEquals("/dashboard/login?error=true", response.getRedirectedUrl());
    }
}
