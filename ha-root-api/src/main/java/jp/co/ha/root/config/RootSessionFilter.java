package jp.co.ha.root.config;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.filter.OncePerRequestFilter;

import jp.co.ha.root.contents.auth.RootSession;
import jp.co.ha.root.contents.auth.service.SessionApiService;

/**
 * セッションに保存した主体を再検証し、当該リクエストに限り現在の権限を付与する。
 *
 * @version 1.0.0
 */
public class RootSessionFilter extends OncePerRequestFilter {

    /** セッションの期限、管理者の登録状態、権限の照合処理 */
    private final SessionApiService sessionApiService;

    /**
     * リクエストごとに使用する照合処理を受け取る。
     *
     * @param sessionApiService
     *     セッション情報の取得サービス
     */
    public RootSessionFilter(SessionApiService sessionApiService) {
        this.sessionApiService = sessionApiService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof RootSession session) {
            var roles = sessionApiService.currentRoles(session);
            if (roles.isEmpty()) {
                new SecurityContextLogoutHandler().logout(request, response, authentication);
            } else {
                var context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(UsernamePasswordAuthenticationToken
                        .authenticated(session, null, roles));
                SecurityContextHolder.setContext(context);
            }
        }
        chain.doFilter(request, response);
    }
}
