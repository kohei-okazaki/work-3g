package jp.co.ha.root.config;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

import io.jsonwebtoken.Jwts;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.root.contents.auth.AuthInfo;
import jp.co.ha.root.contents.auth.request.LoginApiRequest;
import tools.jackson.databind.ObjectMapper;

/**
 * 管理者のログインリクエストを認証し、成功時に応答ヘッダーへ署名済み JWT を付与する。
 *
 * @version 1.0.0
 */
public class JWTAuthenticationFilter extends UsernamePasswordAuthenticationFilter {

    /** JWT の送受信に使用する HTTP ヘッダー名 */
    static final String HEADER_AUTHORIZATION = "Authorization";
    /** JWT を Bearer トークンと識別する認証ヘッダーの接頭辞 */
    static final String TOKEN_PREFIX = "Bearer ";
    /** 管理 API のログイン認証処理を記録するロガー */
    private static final Logger LOG = LoggerFactory
            .getLogger(JWTAuthenticationFilter.class);
    /** ログインAPIのパス */
    private static final String LOGIN_API_PATH = "/api/root/login";
    /** ログインAPIのHTTPメソッド */
    private static final HttpMethod LOGIN_API_METHOD = HttpMethod.POST;
    /** 管理者のログイン ID を受け取るリクエスト項目名 */
    private static final String REQ_PARAM_SEQ_LOGIN_ID = "seq_login_id";
    /** 管理者のパスワードを受け取るリクエスト項目名 */
    private static final String REQ_PARAM_PASSWORD = "password";

    /** ログインリクエストの管理者 ID とパスワードを認証するマネージャー */
    private AuthenticationManager authenticationManager;
    /** 呼び出し元から受け取るパスワードエンコーダー。認証はマネージャーに委譲する。 */
    @SuppressWarnings("unused")
    private PasswordEncoder passwordEncoder;
    /** ログイン成功時に発行する JWT の署名鍵のプロバイダー */
    private JwtSigningKeyProvider provider;

    /**
     * 管理者のログインリクエストを受け付けるパス、HTTP メソッド、認証項目を設定する。
     *
     * @param authenticationManager
     *     管理者 ID とパスワードの照合を委ねる認証マネージャー
     * @param passwordEncoder
     *     呼び出し元の認証設定から受け取るパスワードエンコーダー
     * @param provider
     *     JWT の署名鍵を取得するプロバイダー
     */
    public JWTAuthenticationFilter(AuthenticationManager authenticationManager,
            PasswordEncoder passwordEncoder, JwtSigningKeyProvider provider) {

        this.authenticationManager = authenticationManager;
        this.passwordEncoder = passwordEncoder;
        this.provider = provider;

        // ログインAPIのpathを変更
        setRequiresAuthenticationRequestMatcher(PathPatternRequestMatcher
                .withDefaults()
                .matcher(LOGIN_API_METHOD, LOGIN_API_PATH));

        // ログイン用のID/PWのパラメータ名を変更する
        setUsernameParameter(REQ_PARAM_SEQ_LOGIN_ID);
        setPasswordParameter(REQ_PARAM_PASSWORD);
    }

    @Override
    public Authentication attemptAuthentication(HttpServletRequest request,
            HttpServletResponse response) throws AuthenticationException {

        try {
            // requestパラメータからAPIリクエストFormを読み取る
            LoginApiRequest apiRequest = new ObjectMapper().readValue(
                    request.getInputStream(), LoginApiRequest.class);

            UsernamePasswordAuthenticationToken token = new UsernamePasswordAuthenticationToken(
                    apiRequest.getSeqLoginId(), apiRequest.getPassword(),
                    new ArrayList<>());

            return authenticationManager.authenticate(token);

        } catch (IOException e) {
            LOG.error(e.getMessage());
            throw new RuntimeException(e);
        }
    }

    @Override
    public void successfulAuthentication(HttpServletRequest req, HttpServletResponse res,
            FilterChain chain, Authentication auth) throws IOException, ServletException {

        if (!(auth.getPrincipal() instanceof AuthInfo authInfo)) {
            unsuccessfulAuthentication(req, res,
                    new BadCredentialsException("管理者の認証情報を確認できません"));
            return;
        }
        // システム日付
        LocalDateTime sysdate = DateTimeUtil.getSysDate();
        // 有効期限
        LocalDateTime expire = sysdate.plusHours(8l);

        String token = Jwts.builder()
                .subject(authInfo.getUsername())
                .issuedAt(DateTimeUtil.toDate(sysdate))
                .expiration(DateTimeUtil.toDate(expire))
                .signWith(provider.get())
                .compact();

        res.addHeader(HEADER_AUTHORIZATION, TOKEN_PREFIX + token);
    }

}
