package jp.co.ha.root.config;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import jp.co.ha.root.contents.auth.AuthInfo;
import jp.co.ha.root.contents.auth.RootSession;

/**
 * ログイン要求の資格情報とセッションに残す認証主体を検証する。
 *
 * @version 1.0.0
 */
public class RootLoginFilterTest {

    /**
     * JSONの管理者サイトユーザログイン情報IDとパスワードを認証マネージャーへ引き渡すことを確認する。
     */
    @Test
    void passesLoginCredentialsToAuthenticationManager() {
        AuthenticationManager manager = mock(AuthenticationManager.class);
        var rootAuthInfo = new AuthInfo();
        rootAuthInfo.setSeqRootLoginInfoId(42L);
        rootAuthInfo.setPassword("encoded-test-value");
        var authenticated = UsernamePasswordAuthenticationToken.authenticated(rootAuthInfo, null, List.of());
        when(manager.authenticate(any())).thenReturn(authenticated);
        RootLoginFilter filter = new RootLoginFilter(manager);
        MockHttpServletRequest request = new MockHttpServletRequest("POST",
                "/api/root/login");
        request.setContent("""
                {"seq_login_id":42,"password":"example"}
                """.getBytes(StandardCharsets.UTF_8));

        Instant start = Instant.now();
        Authentication result = filter.attemptAuthentication(request, new MockHttpServletResponse());
        var session = assertInstanceOf(RootSession.class, result.getPrincipal());
        assertTrue(result.isAuthenticated());
        assertEquals("42", result.getName());
        assertNull(result.getCredentials());
        assertTrue(session.matchesVersion(rootAuthInfo.getPassword()));
        assertFalse(session.matchesVersion("changed"));
        assertFalse(session.toString().contains(session.passwordVersion()));
        assertFalse(session.expiresAt().isBefore(start.plus(Duration.ofHours(8))));
        assertFalse(session.expiresAt().isAfter(Instant.now().plus(Duration.ofHours(8))));

        ArgumentCaptor<Authentication> credentials = ArgumentCaptor
                .forClass(Authentication.class);
        verify(manager).authenticate(credentials.capture());
        assertEquals(42L, credentials.getValue().getPrincipal());
        assertEquals("example", credentials.getValue().getCredentials());
    }

    /**
     * 不正なJSONで認証処理を呼び出さないことを確認する。
     */
    @Test
    void rejectsMalformedCredentialsBeforeAuthentication() {
        AuthenticationManager manager = mock(AuthenticationManager.class);
        RootLoginFilter filter = new RootLoginFilter(manager);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setContent("null".getBytes(StandardCharsets.UTF_8));
        assertThrows(BadCredentialsException.class,
                () -> filter.attemptAuthentication(request, new MockHttpServletResponse()));
        request.setContent("{".getBytes(StandardCharsets.UTF_8));

        var failure = assertThrows(BadCredentialsException.class,
                () -> filter.attemptAuthentication(request,
                        new MockHttpServletResponse()));
        assertNull(failure.getCause());
        verifyNoInteractions(manager);
    }

    /**
     * 想定外の主体をセッションへ保存しない。
     *
     * @param principal
     *     不正な認証主体
     */
    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "unexpected-principal")
    void rejectsInvalidPrincipal(String principal) {
        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(principal);
        var filter = new RootLoginFilter(request -> authentication);
        var request = new MockHttpServletRequest();
        request.setContent("""
                {"seq_login_id":42,"password":"example"}
                """.getBytes(StandardCharsets.UTF_8));
        assertThrows(BadCredentialsException.class,
                () -> filter.attemptAuthentication(request, new MockHttpServletResponse()));
        assertNull(request.getSession(false));
    }
}
