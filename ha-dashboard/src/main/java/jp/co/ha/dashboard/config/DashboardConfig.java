package jp.co.ha.dashboard.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.util.HttpSessionMutexListener;

import jp.co.ha.business.config.BusinessConfig;
import jp.co.ha.business.login.DashboardLoginCheck;
import jp.co.ha.business.recovery.RecoverySettings;
import jp.co.ha.business.recovery.service.impl.DashboardUserRecoveryServiceImpl;
import jp.co.ha.business.recovery.service.impl.RecoveryMailQueueServiceImpl;
import jp.co.ha.common.config.CommonConfig;
import jp.co.ha.common.web.filter.AlbRequestFilter;
import jp.co.ha.dashboard.login.auth.DashboardAuthInterceptor;
import jp.co.ha.dashboard.login.auth.DashboardAuthenticationFailureHandler;
import jp.co.ha.dashboard.login.auth.DashboardAuthenticationProvider;
import jp.co.ha.dashboard.login.auth.DashboardAuthenticationSuccessHandler;
import jp.co.ha.dashboard.login.auth.RecoveryVersionInterceptor;
import jp.co.ha.db.config.DbConfig;

/**
 * ダッシュボードアプリケーションの設定クラス
 *
 * @version 1.0.0
 */
@Configuration
@EnableScheduling
@EnableConfigurationProperties(RecoverySettings.class)
@ComponentScan(basePackages = {
        "jp.co.ha.dashboard.*.controller",
        "jp.co.ha.dashboard.*.service.impl",
        "jp.co.ha.dashboard.exception"
})
// commonプロジェクトなどのbean定義を読込
@Import({
        CommonConfig.class,
        DbConfig.class,
        BusinessConfig.class,
        DashboardLoginCheck.class,
        DashboardAuthInterceptor.class,
        DashboardUserRecoveryServiceImpl.class,
        RecoveryMailQueueServiceImpl.class,
        RecoveryVersionInterceptor.class
})
public class DashboardConfig implements WebMvcConfigurer {

    /** 画像を含む画面資材の取得元を同一オリジンに限定する。 */
    private static final String CONTENT_SECURITY_POLICY = "default-src 'none'; script-src 'self'; "
            + "style-src 'self'; img-src 'self'; connect-src 'self'; "
            + "object-src 'none'; base-uri 'none'; frame-ancestors 'none'; form-action 'self'";

    /** 段階導入時に同じポリシーの違反をブラウザーで事前確認する設定 */
    private final boolean reportOnly;

    /** 未認証の利用者にもアクセスを許可する URL パターン */
    private static final String[] authIgnoreUrls = new String[] {
            "/healthz",
            "/login",
            "/accountregist/**",
            "/error",
            "/static/**"
    };

    /** ダッシュボードのリクエストに適用する認証インターセプター */
    private final DashboardAuthInterceptor authInterceptor;

    /** 保護対象の画面を実行する前に回復前のログインセッションを無効にする検証処理 */
    private final RecoveryVersionInterceptor recoveryVersionInterceptor;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param authInterceptor
     *     ダッシュボードのリクエストに適用する認証インターセプター
     * @param recoveryVersionInterceptor
     *     保護対象の画面を実行する前に回復前のログインセッションを無効にする検証処理
     * @param reportOnly
     *     CSPを検証モードで返す場合はtrue
     */
    public DashboardConfig(DashboardAuthInterceptor authInterceptor,
            RecoveryVersionInterceptor recoveryVersionInterceptor,
            @Value("${dashboard.csp.report-only:false}") boolean reportOnly) {
        this.reportOnly = reportOnly;
        this.authInterceptor = authInterceptor;
        this.recoveryVersionInterceptor = recoveryVersionInterceptor;
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/error").setViewName("error/index");
        // ALB の死活監視には画面や依存サービスの詳細を返さない。
        registry.addStatusController("/healthz", HttpStatus.OK);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(recoveryVersionInterceptor)
                .excludePathPatterns(authIgnoreUrls)
                .excludePathPatterns("/accountrecovery/**");
        registry.addInterceptor(authInterceptor).addPathPatterns("/**");
    }

    /**
     * dev の ALB 経由の要求だけで転送ヘッダーを解釈する。
     *
     * @param host
     *     公開ホスト名
     * @param subnets
     *     ALB の配置先 CIDR
     * @return HTTPS 終端の検証フィルター
     */
    @Bean
    @Profile("dev")
    static AlbRequestFilter albRequestFilter(@Value("${app.alb.host:}") String host,
            @Value("${app.alb.subnets:}") String[] subnets) {
        return new AlbRequestFilter(host, subnets, 0, "/healthz");
    }

    /**
     * 公開の回復画面にフォームのCSRF保護と遷移元情報の除外を適用する。
     *
     * @param http
     *     回復経路専用のセキュリティ設定を構成するビルダー
     * @return ダッシュボード共通設定より先に適用するフィルターチェーン
     * @throws Exception
     *     セキュリティ設定を構成できない場合
     */
    @Bean
    @Order(1)
    SecurityFilterChain recoverySecurityFilterChain(HttpSecurity http) throws Exception {
        var deniedHandler = new AccessDeniedHandlerImpl();
        deniedHandler.setErrorPage("/accountrecovery/denied");
        return http
                .securityMatcher(PathPatternRequestMatcher.withDefaults().matcher("/accountrecovery/**"))
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .csrf(Customizer.withDefaults())
                .exceptionHandling(exceptions -> exceptions.accessDeniedHandler(deniedHandler))
                .requestCache(cache -> cache.disable())
                .headers(this::configureHeaders)
                .build();
    }

    /**
     * 同じブラウザの並行リクエストが同一のセッションミューテックスを参照できるようにする。
     *
     * @return セッション開始時にミューテックスを登録するリスナー
     */
    @Bean
    HttpSessionMutexListener recoverySessionMutexListener() {
        return new HttpSessionMutexListener();
    }

    /**
     * 通常画面の公開範囲とCSRF保護、フォームログイン、POSTによるログアウトを構成する。
     *
     * @param http
     *     HTTP リクエストのセキュリティ設定を組み立てるビルダー
     * @param authenticationProvider
     *     メールアドレスとパスワードを検証する認証プロバイダー
     * @param authenticationSuccessHandler
     *     ログイン成功時にセッションを初期化するハンドラー
     * @param authenticationFailureHandler
     *     ログイン失敗時にエラーメッセージを保持するハンドラー
     * @return ダッシュボード用のセキュリティフィルターチェーン
     * @throws Exception
     *     セキュリティフィルターチェーンの構築に失敗した場合
     */
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
            DashboardAuthenticationProvider authenticationProvider,
            DashboardAuthenticationSuccessHandler authenticationSuccessHandler,
            DashboardAuthenticationFailureHandler authenticationFailureHandler)
            throws Exception {

        http
                .headers(this::configureHeaders)
                // 失敗時に親の同じProviderで再試行して1要求を二重に集計しない。
                .authenticationManager(new ProviderManager(authenticationProvider))
                .sessionManagement(session -> session.sessionFixation(fixation -> fixation.changeSessionId()))
                .requestCache(cache -> cache.disable())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(authIgnoreUrls).permitAll()
                        .anyRequest().authenticated())
                .csrf(Customizer.withDefaults())
                .formLogin(form -> form
                        .loginPage("/login")
                        .loginProcessingUrl("/login")
                        .usernameParameter("mailAddress")
                        .passwordParameter("password")
                        .successHandler(authenticationSuccessHandler)
                        .failureHandler(authenticationFailureHandler)
                        .permitAll())
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?isLogout=true")
                        .invalidateHttpSession(true)
                        .deleteCookies("JSESSIONID")
                        .permitAll());

        return http.build();
    }

    /**
     * 通常画面と回復画面に共通のレスポンスヘッダーを設定する。
     *
     * @param headers
     *     Spring Securityの既定ヘッダーを含む設定
     */
    private void configureHeaders(HeadersConfigurer<HttpSecurity> headers) {
        headers.addHeaderWriter((request, response) -> {
            // Excelビューが設定するキャッシュ方針も、添付ファイルの送信直前に上書きする。
            if (response.containsHeader(HttpHeaders.CONTENT_DISPOSITION)) {
                response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
                response.setHeader(HttpHeaders.PRAGMA, "no-cache");
                response.setDateHeader(HttpHeaders.EXPIRES, 0);
            }
        }).httpStrictTransportSecurity(hsts -> hsts
                        .requestMatcher(AlbRequestFilter::isTrustedHttps)
                        .maxAgeInSeconds(86400).includeSubDomains(false).preload(false))
                .referrerPolicy(policy -> policy.policy(ReferrerPolicy.NO_REFERRER))
                .permissionsPolicyHeader(policy -> policy.policy("camera=(), microphone=(), geolocation=()"))
                .contentSecurityPolicy(policy -> {
                    policy.policyDirectives(CONTENT_SECURITY_POLICY);
                    if (reportOnly) {
                        policy.reportOnly();
                    }
                });
    }

}
