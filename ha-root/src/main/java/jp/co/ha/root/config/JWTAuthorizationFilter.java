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
 * リクエストの JWT を検証し、確認できた管理者の識別子をセキュリティコンテキストに設定する。
 *
 * @version 1.0.0
 */
public class JWTAuthorizationFilter extends BasicAuthenticationFilter {

    /** スーパークラスの初期化にも渡す認証マネージャー */
    @SuppressWarnings("unused")
    private AuthenticationManager authenticationManager;
    /** 受け取った JWT の署名を検証するための鍵のプロバイダー */
    JwtSigningKeyProvider provider;

    /**
     * 認証フィルターを初期化し、受信した JWT の検証に使用する署名鍵の取得先を設定する。
     *
     * @param authenticationManager
     *     スーパークラスに渡す認証マネージャー
     * @param provider
     *     JWT の署名鍵を取得するプロバイダー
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
     * JWT の署名を検証し、トークンのサブジェクトから管理者の認証情報を組み立てる。
     *
     * @param request
     *     JWT を認証ヘッダーに含む HTTP リクエスト
     * @return 検証済みの管理者の認証情報。トークンまたはサブジェクトが得られない場合は {@code null}
     * @throws io.jsonwebtoken.JwtException
     *     JWT の解析、署名の検証、有効期限などの確認に失敗した場合
     * @throws IllegalArgumentException
     *     Bearer 接頭辞を除くと、トークンが空白または空になる場合
     * @throws IllegalStateException
     *     署名鍵を取得できない場合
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
