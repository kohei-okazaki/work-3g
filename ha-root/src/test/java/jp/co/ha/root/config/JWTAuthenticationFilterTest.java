package jp.co.ha.root.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import jakarta.servlet.ServletException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import javax.crypto.SecretKey;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;

import jp.co.ha.root.contents.auth.AuthInfo;

/**
 * ログイン要求の資格情報と認証成功時に発行する署名済みトークンを検証する。
 *
 * @version 1.0.0
 */
public class JWTAuthenticationFilterTest {

    /**
     * JSONのログインIDとパスワードを認証マネージャーへ引き渡すことを確認する。
     */
    @Test
    void passesLoginCredentialsToAuthenticationManager() {
        AuthenticationManager manager = mock(AuthenticationManager.class);
        Authentication authenticated = mock(Authentication.class);
        when(manager.authenticate(any())).thenReturn(authenticated);
        JWTAuthenticationFilter filter = new JWTAuthenticationFilter(manager,
                mock(PasswordEncoder.class), mock(JwtSigningKeyProvider.class));
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/root/login");
        request.setContent("""
                {"seq_login_id":42,"password":"example"}
                """.getBytes(StandardCharsets.UTF_8));

        assertSame(authenticated, filter.attemptAuthentication(request,
                new MockHttpServletResponse()));

        ArgumentCaptor<Authentication> credentials = ArgumentCaptor.forClass(Authentication.class);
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
        JWTAuthenticationFilter filter = new JWTAuthenticationFilter(manager,
                mock(PasswordEncoder.class), mock(JwtSigningKeyProvider.class));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setContent("{".getBytes(StandardCharsets.UTF_8));

        assertThrows(RuntimeException.class,
                () -> filter.attemptAuthentication(request, new MockHttpServletResponse()));
        verifyNoInteractions(manager);
    }

    /**
     * 認証成功時に、ログインIDと有効期間8時間を持つJWTが発行されることを確認する。
     *
     * @throws IOException
     *     レスポンス処理に失敗した場合
     * @throws ServletException
     *     フィルターチェーンの処理に失敗した場合
     */
    @Test
    void returnsVerifiableBearerToken() throws IOException, ServletException {
        SecretKey key = Jwts.SIG.HS256.key().build();
        JwtSigningKeyProvider provider = mock(JwtSigningKeyProvider.class);
        when(provider.get()).thenReturn(key);
        JWTAuthenticationFilter filter = new JWTAuthenticationFilter(
                authentication -> authentication, mock(PasswordEncoder.class), provider);
        AuthInfo principal = new AuthInfo();
        principal.setSeqRootLoginInfoId(42L);
        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
                principal, null, List.of());
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.successfulAuthentication(new MockHttpServletRequest(), response,
                new MockFilterChain(), authentication);

        String authorization = response.getHeader("Authorization");
        assertNotNull(authorization);
        assertTrue(authorization.startsWith("Bearer "));
        Claims claims = Jwts.parser().verifyWith(key).build()
                .parseSignedClaims(authorization.substring("Bearer ".length())).getPayload();
        assertEquals("42", claims.getSubject());
        assertEquals(Duration.ofHours(8),
                Duration.between(claims.getIssuedAt().toInstant(),
                        claims.getExpiration().toInstant()));
    }
}
