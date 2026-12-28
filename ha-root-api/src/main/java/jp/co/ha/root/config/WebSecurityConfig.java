package jp.co.ha.root.config;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.security.autoconfigure.actuate.web.servlet.EndpointRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import jp.co.ha.common.web.filter.AlbRequestFilter;
import jp.co.ha.root.contents.auth.service.SessionApiService;

/**
 * 管理 API のセッション認証、操作権限、CSRF と CORS の境界を定義する。
 *
 * @version 1.0.0
 */
@Configuration
@EnableMethodSecurity
public class WebSecurityConfig {

    /** 許可する管理画面のオリジン */
    private final ApplicationProperties applicationProperties;

    /**
     * 管理画面との通信に使用する設定を受け取る。
     *
     * @param applicationProperties
     *     CORS で許可する管理画面の URL を提供する設定
     */
    public WebSecurityConfig(ApplicationProperties applicationProperties) {
        this.applicationProperties = applicationProperties;
    }

    /**
     * JSON ログインでもセッション固定と CSRF を防ぎ、明示した操作のみ許可する。
     *
     * @param http
     *     HTTP セキュリティ設定
     * @param authentication
     *     認証マネージャーの取得元
     * @param sessionApiService
     *     認証主体の再検証処理
     * @param secure
     *     セッション Cookie の Secure 設定
     * @return 管理 API 用のセキュリティフィルターチェーン
     * @throws Exception
     *     認証マネージャーまたはチェーンの構築に失敗した場合
     */
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
            AuthenticationConfiguration authentication, SessionApiService sessionApiService,
            @Value("${server.servlet.session.cookie.secure:true}") boolean secure) throws Exception {
        var repository = new HttpSessionSecurityContextRepository();
        var csrf = new HttpSessionCsrfTokenRepository();
        var login = new RootLoginFilter(authentication.getAuthenticationManager());
        login.setSecurityContextRepository(repository);
        login.setSessionAuthenticationStrategy(new CompositeSessionAuthenticationStrategy(
                List.of(new ChangeSessionIdAuthenticationStrategy(), new CsrfAuthenticationStrategy(csrf))));
        var expired = ResponseCookie.from("ROOTSESSION", "").path("/api/root")
                .httpOnly(true).secure(secure).sameSite("Lax").maxAge(0).build();

        http.cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .headers(headers -> headers.httpStrictTransportSecurity(hsts -> hsts
                        .requestMatcher(AlbRequestFilter::isTrustedHttps)
                        .maxAgeInSeconds(86400).includeSubDomains(false).preload(false)))
                .securityContext(context -> context.securityContextRepository(repository))
                .requestCache(cache -> cache.disable())
                .csrf(config -> config.csrfTokenRepository(csrf))
                .addFilter(login)
                .addFilterBefore(new RootSessionFilter(sessionApiService), CsrfFilter.class)
                .logout(logout -> logout.logoutRequestMatcher(PathPatternRequestMatcher.withDefaults()
                        .matcher(HttpMethod.POST, "/api/root/logout"))
                        .logoutSuccessHandler((request, response, auth) -> {
                            response.addHeader(HttpHeaders.SET_COOKIE, expired.toString());
                            response.setStatus(HttpStatus.NO_CONTENT.value());
                        }))
                .exceptionHandling(errors -> errors.authenticationEntryPoint(
                        new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
                        .accessDeniedHandler((request, response, cause) ->
                                response.setStatus(HttpStatus.FORBIDDEN.value())))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(EndpointRequest.to(HealthEndpoint.class)).permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/root/session").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/root/login", "/api/root/user").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/root/user/{id}", "/api/root/roles")
                        .authenticated()
                        .requestMatchers(HttpMethod.PUT, "/api/root/user/{id}").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/root/dashboard_user", "/api/root/apidata",
                                "/api/root/healthinfo", "/api/root/news", "/api/root/note",
                                "/api/root/top", "/api/root/top/dashboard_user",
                                "/api/root/top/healthinfo", "/api/root/top/apidata",
                                "/api/root/top/summary", "/api/root/top/recent",
                                "/api/root/inquiry", "/api/root/inquiry/status",
                                "/api/root/inquiry/notice", "/api/root/job").hasAuthority("01")
                        .requestMatchers(HttpMethod.POST, "/api/root/news", "/api/root/note")
                        .hasAuthority("02")
                        .requestMatchers(HttpMethod.PUT, "/api/root/dashboard_user/{seq_user_id}",
                                "/api/root/healthinfo/{id}",
                                "/api/root/news/{id}", "/api/root/note/{id}", "/api/root/inquiry/{id}")
                        .hasAuthority("02")
                        .requestMatchers(HttpMethod.DELETE, "/api/root/news/{id}", "/api/root/note/{id}")
                        .hasAuthority("02")
                        .anyRequest().denyAll());

        return http.build();
    }

    /**
     * 許可した管理画面からの Cookie と CSRF ヘッダーを伴う要求に限定する。
     *
     * @return 管理 API のパスに適用する CORS 設定
     */
    @Bean
    CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE"));
        cors.setAllowedHeaders(List.of(HttpHeaders.CONTENT_TYPE, "X-CSRF-TOKEN"));
        if (!applicationProperties.frontUrl().isEmpty()) {
            cors.addAllowedOrigin(applicationProperties.frontUrl());
        }
        cors.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/root/**", cors);
        return source;
    }
}
