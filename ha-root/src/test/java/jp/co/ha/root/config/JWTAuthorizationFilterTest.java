package jp.co.ha.root.config;

import static jp.co.ha.root.config.JWTAuthenticationFilter.HEADER_AUTHORIZATION;
import static jp.co.ha.root.config.JWTAuthenticationFilter.TOKEN_PREFIX;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.util.List;

import javax.crypto.SecretKey;

import jakarta.servlet.ServletException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import io.jsonwebtoken.Jwts;

/**
 * JWT 処理時の認証コンテキストと、認証情報を引き継ぐ条件を検証する。
 *
 * @version 1.0.0
 */
public class JWTAuthorizationFilterTest {

    /** 実行環境の署名鍵に依存せず JWT を検証するための鍵プロバイダー */
    private final JwtSigningKeyProvider PROVIDER = mock(JwtSigningKeyProvider.class);

    /** リクエスト処理時のコンテキスト登録を検証するフィルター */
    private final JWTAuthorizationFilter FILTER = new JWTAuthorizationFilter(
            authentication -> authentication, PROVIDER);

    /** フィルター処理前のコンテキストが保持する認証情報 */
    private final Authentication PREVIOUS_AUTHENTICATION =
            UsernamePasswordAuthenticationToken.authenticated("previous-user", null, List.of());

    /** フィルター処理前から参照されている認証コンテキスト */
    private final SecurityContext PREVIOUS_CONTEXT = SecurityContextHolder.createEmptyContext();

    /**
     * フィルター処理前に別の認証情報を持つコンテキストを用意する。
     */
    @BeforeEach
    void setUp() {
        PREVIOUS_CONTEXT.setAuthentication(PREVIOUS_AUTHENTICATION);
        SecurityContextHolder.setContext(PREVIOUS_CONTEXT);
    }

    /**
     * 後続テストにリクエストの認証情報を持ち越さないようにする。
     */
    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    /**
     * 有効な JWT は新しいコンテキストに登録され、元の認証情報が保たれることを確認する。
     *
     * @throws IOException
     *     フィルター処理に失敗した場合
     * @throws ServletException
     *     フィルター処理に失敗した場合
     */
    @Test
    void authenticatesInNewContext() throws IOException, ServletException {
        filterRequest(createBearerRequest("jwt-user"));

        SecurityContext context = SecurityContextHolder.getContext();
        assertNotSame(PREVIOUS_CONTEXT, context);
        assertEquals("jwt-user", context.getAuthentication().getName());
        assertTrue(context.getAuthentication().isAuthenticated());
        assertSame(PREVIOUS_AUTHENTICATION, PREVIOUS_CONTEXT.getAuthentication());
    }

    /**
     * Bearer 認証以外のリクエストは元のコンテキストを引き継ぐことを確認する。
     *
     * @param authorization
     *     Authorization ヘッダー値。未指定の場合は null
     * @throws IOException
     *     フィルター処理に失敗した場合
     * @throws ServletException
     *     フィルター処理に失敗した場合
     */
    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "Basic test")
    void preservesContextWithoutBearerToken(String authorization)
            throws IOException, ServletException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        if (authorization != null) {
            request.addHeader(HEADER_AUTHORIZATION, authorization);
        }

        filterRequest(request);

        assertSame(PREVIOUS_CONTEXT, SecurityContextHolder.getContext());
        assertSame(PREVIOUS_AUTHENTICATION, PREVIOUS_CONTEXT.getAuthentication());
    }

    /**
     * JWT にユーザー識別子がない場合は、新しいコンテキストが未認証となることを確認する。
     *
     * @throws IOException
     *     フィルター処理に失敗した場合
     * @throws ServletException
     *     フィルター処理に失敗した場合
     */
    @Test
    void leavesNewContextUnauthenticatedWithoutSubject() throws IOException, ServletException {
        filterRequest(createBearerRequest(null));

        SecurityContext context = SecurityContextHolder.getContext();
        assertNotSame(PREVIOUS_CONTEXT, context);
        assertNull(context.getAuthentication());
        assertSame(PREVIOUS_AUTHENTICATION, PREVIOUS_CONTEXT.getAuthentication());
    }

    /**
     * テストごとに生成した鍵で JWT に署名し、リクエストのヘッダーに設定する。
     *
     * @param subject
     *     JWT に設定するユーザー識別子。省略する場合は null
     * @return 署名済みの JWT を含むリクエスト
     */
    private MockHttpServletRequest createBearerRequest(String subject) {
        SecretKey key = Jwts.SIG.HS256.key().build();
        when(PROVIDER.get()).thenReturn(key);
        String token = Jwts.builder().id("context-test").subject(subject).signWith(key).compact();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HEADER_AUTHORIZATION, TOKEN_PREFIX + token);
        return request;
    }

    /**
     * フィルターを実行し、後続チェーンにリクエストが渡ることを確認する。
     *
     * @param request
     *     フィルターが受け取るリクエスト
     * @throws IOException
     *     フィルター処理に失敗した場合
     * @throws ServletException
     *     フィルター処理に失敗した場合
     */
    private void filterRequest(MockHttpServletRequest request) throws IOException, ServletException {
        MockFilterChain chain = new MockFilterChain();
        FILTER.doFilter(request, new MockHttpServletResponse(), chain);
        assertSame(request, chain.getRequest());
    }
}
