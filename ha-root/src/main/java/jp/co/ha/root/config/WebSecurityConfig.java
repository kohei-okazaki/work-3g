package jp.co.ha.root.config;

import java.util.List;

import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.security.autoconfigure.actuate.web.servlet.EndpointRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.authentication.Http403ForbiddenEntryPoint;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * SpringSecurityによる認証設定クラス<br>
 * RootAPIの実行を行ってもよいかなどをトークンより判定する
 *
 * @version 1.0.0
 */
@Configuration
@EnableMethodSecurity
@Import(JwtConfig.class)
public class WebSecurityConfig {

    /** ログインと管理者登録のために認証前でも利用できる API パス */
    private static final String[] AUTH_IGNORE_URL = new String[] { "/api/root/login",
            "/api/root/user" };

    /** CORS で許可する管理画面の URL を提供する設定 */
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
     * 管理 API に JWT 認証と CORS を適用し、既存の認証不要 API と Actuator のヘルスチェックを許可する。
     * サーバー側に認証セッションは作成しない。
     *
     * @param http
     *     HTTP リクエストのセキュリティ設定を組み立てるビルダー
     * @param authentication
     *     管理者のログインに使用する認証マネージャーの取得元
     * @param encoder
     *     ログインに成功した管理者の JWT 発行処理
     * @param decoder
     *     保護 API に渡された JWT の検証処理
     * @return 管理 API 用のセキュリティフィルターチェーン
     * @throws Exception
     *     認証マネージャーまたはフィルターチェーンの構築に失敗した場合
     */
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
            AuthenticationConfiguration authentication, @Lazy JwtEncoder encoder,
            @Lazy JwtDecoder decoder) throws Exception {

        var forbidden = new Http403ForbiddenEntryPoint();
        var denied = new AccessDeniedHandlerImpl();
        http
                // CORS 設定
                .cors(cors -> cors.configurationSource(this.corsConfigurationSource()))
                // 認証不要URL 許可
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(AUTH_IGNORE_URL).permitAll()
                        .requestMatchers(EndpointRequest.to(HealthEndpoint.class)).permitAll()
                        .anyRequest().authenticated())
                // CSRF 無効化
                .csrf(csrf -> csrf.disable())
                .addFilter(new JWTAuthenticationFilter(authentication.getAuthenticationManager(), encoder))
                .exceptionHandling(errors -> errors.authenticationEntryPoint(forbidden)
                        .accessDeniedHandler(denied))
                .oauth2ResourceServer(server -> server
                        .authenticationEntryPoint(forbidden)
                        .accessDeniedHandler(denied)
                        .jwt(jwt -> jwt.decoder(decoder)
                                // 既存の文字列の主体を維持し、scope などから業務権限を付与しない。
                                .jwtAuthenticationConverter(token -> UsernamePasswordAuthenticationToken
                                        .authenticated(token.getSubject(), null, List.of()))))
                // セッション 設定
                .sessionManagement(
                        sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        return http.build();
    }

    /**
     * 設定された管理画面からのアクセスを許可し、JWT の応答ヘッダーを参照できるようにする。
     *
     * @return 管理 API のパスに適用する CORS 設定
     */
    @Bean
    CorsConfigurationSource corsConfigurationSource() {

        CorsConfiguration corsConfiguration = new CorsConfiguration();
        corsConfiguration.addAllowedMethod(CorsConfiguration.ALL);
        corsConfiguration.addAllowedHeader(CorsConfiguration.ALL);
        corsConfiguration.addExposedHeader(JWTAuthenticationFilter.HEADER_AUTHORIZATION);
        corsConfiguration.addAllowedOrigin(applicationProperties.frontUrl());
        corsConfiguration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource corsSource = new UrlBasedCorsConfigurationSource();
        corsSource.registerCorsConfiguration("/**", corsConfiguration);

        return corsSource;
    }

}
