package jp.co.ha.root.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.security.autoconfigure.actuate.web.servlet.EndpointRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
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
public class WebSecurityConfig {

    /** ログインと管理者登録のために認証前でも利用できる API パス */
    private static final String[] AUTH_IGNORE_URL = new String[] { "/api/root/login",
            "/api/root/user" };

    /** ログイン時に入力されたパスワードを保存値と照合するエンコーダー */
    private final PasswordEncoder passwordEncoder;
    /** CORS で許可する管理画面の URL を提供する設定 */
    private final ApplicationProperties applicationProperties;
    /** JWT の発行と検証に使用する署名鍵のプロバイダー */
    private final JwtSigningKeyProvider provider;

    /**
     * 管理 API のセキュリティ設定を初期化し、ログイン認証を構成する。
     *
     * @param userDetailsService
     *     管理者 ID からログインに必要な利用者情報を取得する認証サービス
     * @param passwordEncoder
     *     ログイン時に入力されたパスワードを保存値と照合するエンコーダー
     * @param applicationProperties
     *     CORS で許可する管理画面の URL を提供する設定
     * @param provider
     *     JWT の発行と検証に使用する署名鍵のプロバイダー
     * @param auth
     *     管理者のログイン認証に使用するビルダー
     * @throws Exception
     *     ログイン認証の構成に失敗した場合
     */
    WebSecurityConfig(@Qualifier("authService") UserDetailsService userDetailsService,
            @Qualifier("passwordEncoderImpl") PasswordEncoder passwordEncoder,
            ApplicationProperties applicationProperties, JwtSigningKeyProvider provider,
            AuthenticationManagerBuilder auth) throws Exception {
        this.passwordEncoder = passwordEncoder;
        this.applicationProperties = applicationProperties;
        this.provider = provider;
        auth.userDetailsService(userDetailsService)
                .passwordEncoder(passwordEncoder);
    }

    /**
     * 管理 API に JWT 認証と CORS を適用し、既存の認証不要 API と Actuator のヘルスチェックを許可する。
     * サーバー側に認証セッションは作成しない。
     *
     * @param http
     *     HTTP リクエストのセキュリティ設定を組み立てるビルダー
     * @return 管理 API 用のセキュリティフィルターチェーン
     * @throws Exception
     *     認証マネージャーまたはフィルターチェーンの構築に失敗した場合
     */
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

        AuthenticationManagerBuilder builder = http
                .getSharedObject(AuthenticationManagerBuilder.class);
        AuthenticationManager manager = builder.build();

        http
                .authenticationManager(manager)
                // CORS 設定
                .cors(cors -> cors.configurationSource(this.corsConfigurationSource()))
                // 認証不要URL 許可
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(AUTH_IGNORE_URL).permitAll()
                        .requestMatchers(EndpointRequest.to(HealthEndpoint.class)).permitAll()
                        .anyRequest().authenticated())
                // CSRF 無効化
                .csrf(csrf -> csrf.disable())
                // 認証フィルター 追加
                .addFilter(
                        new JWTAuthenticationFilter(manager, passwordEncoder, provider))
                // 認可フィルター 追加
                .addFilter(new JWTAuthorizationFilter(manager, provider))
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
        corsConfiguration.addAllowedOrigin(applicationProperties.getFrontUrl());
        corsConfiguration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource corsSource = new UrlBasedCorsConfigurationSource();
        corsSource.registerCorsConfiguration("/**", corsConfiguration);

        return corsSource;
    }

}
