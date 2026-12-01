package jp.co.ha.root.config;

import static jp.co.ha.root.config.JWTAuthenticationFilter.*;

import java.io.IOException;
import java.util.ArrayList;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;

import io.jsonwebtoken.Jwts;
import jp.co.ha.common.util.StringUtil;

/**
 * 認可フィルター
 *
 * @version 1.0.0
 */
public class JWTAuthorizationFilter extends BasicAuthenticationFilter {

    /** 認証情報管理クラス */
    @SuppressWarnings("unused")
    private AuthenticationManager authenticationManager;
    /** Provider */
    JwtSigningKeyProvider provider;

    /**
     * コンストラクタ
     *
     * @param authenticationManager
     *     認証情報管理クラス
     * @param provider
     *     Provider
     */
    public JWTAuthorizationFilter(AuthenticationManager authenticationManager,
            JwtSigningKeyProvider provider) {
        super(authenticationManager);
        this.authenticationManager = authenticationManager;
        this.provider = provider;
    }

    @Override
    public void doFilterInternal(HttpServletRequest req, HttpServletResponse res,
            FilterChain chain) throws IOException, ServletException {

        String header = req.getHeader(HEADER_AUTHORIZATION);
        if (header == null || !header.startsWith(TOKEN_PREFIX)) {
            chain.doFilter(req, res);
            return;
        }

        // AuthorizationヘッダのBearer Prefixである場合
        UsernamePasswordAuthenticationToken authentication = getAuthentication(req);

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        chain.doFilter(req, res);
    }

    /**
     * 認証情報を返す
     *
     * @param request
     *     HTTPリクエスト情報
     * @return 認証情報
     */
    private UsernamePasswordAuthenticationToken getAuthentication(
            HttpServletRequest request) {

        // tokenを取得
        String token = request.getHeader(HEADER_AUTHORIZATION);

        if (StringUtil.isEmpty(token)) {
            // トークンが未指定の場合
            return null;
        }

        String rawToken = token.replace(TOKEN_PREFIX, "");

        // parse the token.
        String user = Jwts.parser()
                .verifyWith(provider.get())
                .build()
                .parseSignedClaims(rawToken)
                .getPayload()
                .getSubject();

        if (user == null) {
            // tokenをparseした結果nullの場合
            return null;
        }

        return new UsernamePasswordAuthenticationToken(user, null, new ArrayList<>());
    }

}
