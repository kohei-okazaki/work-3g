package jp.co.ha.root.config;

import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

import jp.co.ha.business.config.PasswordConfig;
import jp.co.ha.root.contents.auth.AuthInfo;
import jp.co.ha.root.contents.auth.RootSession;
import jp.co.ha.root.contents.auth.request.LoginApiRequest;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * 管理者のログインリクエストを認証し、セッションへ渡す情報を最小限に絞る。
 *
 * @version 1.0.0
 */
public class RootLoginFilter extends UsernamePasswordAuthenticationFilter {

    /** ログインAPIのパス */
    private static final String LOGIN_API_PATH = "/api/root/login";
    /** ログインAPIのHTTPメソッド */
    private static final HttpMethod LOGIN_API_METHOD = HttpMethod.POST;
    /** 管理者サイトユーザログイン情報IDを受け取るリクエスト項目名 */
    private static final String REQ_PARAM_SEQ_LOGIN_ID = "seq_login_id";
    /** 管理者のパスワードを受け取るリクエスト項目名 */
    private static final String REQ_PARAM_PASSWORD = "password";

    /**
     * 管理者のログインリクエストを受け付けるパス、HTTP メソッド、認証項目を設定する。
     *
     * @param authenticationManager
     *     管理者サイトユーザログイン情報IDとパスワードの照合を委ねる認証マネージャー
     */
    public RootLoginFilter(AuthenticationManager authenticationManager) {
        super(authenticationManager);
        setAuthenticationSuccessHandler((request, response, authentication) ->
                response.setStatus(HttpServletResponse.SC_OK));
        setAuthenticationFailureHandler((request, response, failure) ->
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED));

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

            if (apiRequest == null || !PasswordConfig.isValidInput(apiRequest.getPassword())) {
                throw new BadCredentialsException("管理者の認証情報を確認できません");
            }
            var authentication = getAuthenticationManager().authenticate(UsernamePasswordAuthenticationToken
                    .unauthenticated(apiRequest.getSeqLoginId(), apiRequest.getPassword()));
            if (!(authentication.getPrincipal() instanceof AuthInfo rootAuthInfo)) {
                throw new BadCredentialsException("管理者の認証情報を確認できません");
            }
            return UsernamePasswordAuthenticationToken.authenticated(
                    RootSession.start(rootAuthInfo), null, rootAuthInfo.getAuthorities());
        } catch (IOException | JacksonException _) {
            throw new BadCredentialsException("管理者の認証情報を確認できません");
        }
    }
}
