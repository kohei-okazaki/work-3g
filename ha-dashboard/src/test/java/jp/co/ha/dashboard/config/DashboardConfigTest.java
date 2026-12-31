package jp.co.ha.dashboard.config;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.aop.framework.autoproxy.AbstractAutoProxyCreator;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionEvaluationReport;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration;
import org.springframework.boot.servlet.autoconfigure.MultipartAutoConfiguration;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockPart;
import org.springframework.security.config.BeanIds;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.multipart.support.StandardServletMultipartResolver;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.web.servlet.handler.SimpleUrlHandlerMapping;

import jp.co.ha.business.api.healthinfoapp.HealthInfoRegistApi;
import jp.co.ha.common.system.SessionComponent;
import jp.co.ha.dashboard.login.auth.DashboardAuthenticationFailureHandler;
import jp.co.ha.dashboard.login.auth.DashboardAuthenticationProvider;
import jp.co.ha.dashboard.login.auth.DashboardAuthenticationSuccessHandler;
import tools.jackson.databind.json.JsonMapper;

/**
 * ダッシュボードの認証境界と Spring Boot による構成を検証する。
 *
 * @version 1.0.0
 */
public class DashboardConfigTest {

    /**
     * 各環境のセッション期限、Cookie属性と追跡方法を設定ファイルから確認する。
     *
     * @param profile
     *     起動時のプロファイル
     */
    @ParameterizedTest
    @ValueSource(strings = { "default", "local", "dev" })
    void configuresSessionPolicy(String profile) {
        new WebApplicationContextRunner()
                .withPropertyValues("spring.config.location=classpath:/application.yml",
                        "spring.profiles.active=" + profile)
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    var env = context.getEnvironment();
                    assertEquals("none", env.getRequiredProperty("server.request.header.forwarded.strategy"));
                    assertEquals("30m", env.getRequiredProperty("server.servlet.session.timeout"));
                    assertEquals("8h", env.getRequiredProperty("dashboard.session.absolute-timeout"));
                    assertEquals("cookie", env.getRequiredProperty("server.servlet.session.tracking-modes"));
                    String cookie = "server.servlet.session.cookie.";
                    assertTrue(env.getRequiredProperty(cookie + "http-only", Boolean.class));
                    assertEquals("lax", env.getRequiredProperty(cookie + "same-site"));
                    assertEquals(!profile.equals("local"), env.getRequiredProperty(cookie + "secure", Boolean.class));
                });
    }

    /** Spring Boot が構成したリゾルバーで CSV フォームのファイルを取得できることを確認する。 */
    @Test
    void resolvesCsvUploadWithBootAutoConfiguration() {
        dashboardContext().run(context -> {
            assertNull(context.getStartupFailure());
            String beanName = DispatcherServlet.MULTIPART_RESOLVER_BEAN_NAME;
            var definition = context.getBeanFactory().getBeanDefinition(beanName);
            assertEquals(MultipartAutoConfiguration.class,
                    context.getType(definition.getFactoryBeanName()));

            var resolver = context.getBean(beanName,
                    StandardServletMultipartResolver.class);
            byte[] csv = "1,170,65\n".getBytes(StandardCharsets.UTF_8);
            var request = new MockHttpServletRequest("POST", "/healthinfofile/confirm");
            request.setContentType("multipart/form-data; boundary=csv");
            request.addPart(new MockPart("multipartFile", "health.csv", csv));

            assertTrue(resolver.isMultipart(request));
            var file = resolver.resolveMultipart(request).getFile("multipartFile");
            assertNotNull(file);
            assertEquals("health.csv", file.getOriginalFilename());
            assertArrayEquals(csv, file.getBytes());
        });
    }

    /** 健康情報登録 API の共通処理にクラスベースの AOP プロキシが一つ適用されることを確認する。 */
    @Test
    void proxiesApiWithBootAutoConfiguration() {
        dashboardContext().run(context -> {
            assertNull(context.getStartupFailure());
            assertEquals(1,
                    context.getBeanNamesForType(AbstractAutoProxyCreator.class).length);
            assertTrue(AopUtils.isCglibProxy(context.getBean(HealthInfoRegistApi.class)));
        });
    }

    /** 未ログインでも Vite が生成した共通 CSS を取得でき、削除した CSS は配信されないことを確認する。 */
    @Test
    void servesStaticResourcesWithBootAutoConfiguration() {
        new WebApplicationContextRunner()
                .withPropertyValues("spring.config.location=classpath:/application.yml")
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withConfiguration(AutoConfigurations.of(WebMvcAutoConfiguration.class,
                        ServletWebSecurityAutoConfiguration.class))
                .withUserConfiguration(SecurityFixture.class)
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    var mappings = context
                            .getBean("resourceHandlerMapping",
                                    SimpleUrlHandlerMapping.class)
                            .getHandlerMap();
                    assertTrue(mappings.containsKey("/static/**"),
                            "静的リソース用の /static/** が登録されていません。");
                    var mvc = MockMvcBuilders.webAppContextSetup(context)
                            .addFilters(context.getBean("springSecurityFilterChain",
                                    FilterChainProxy.class))
                            .build();
                    var manifest = new ClassPathResource("META-INF/dashboard/manifest.json");
                    String style = JsonMapper.builder().build().readTree(manifest.getContentAsByteArray())
                            .required("frontend/entries/ui.ts").required("css").required(0).asString();
                    byte[] css = new ClassPathResource(style).getContentAsByteArray();
                    mvc.perform(get("/" + style))
                            .andExpect(status().isOk())
                            .andExpect(content().contentTypeCompatibleWith("text/css"))
                            .andExpect(content().bytes(css));
                    mvc.perform(get("/static/css/mobile.css"))
                            .andExpect(status().isNotFound());
                    mvc.perform(get("/static/css/missing.css"))
                            .andExpect(status().isNotFound());
                });
    }

    /** 親POMから Actuator を継承したダッシュボードで管理エンドポイントの HTTP 公開が無効であることを確認する。 */
    @Test
    void disablesManagementHttpEndpoints() {
        new WebApplicationContextRunner()
                .withPropertyValues("spring.config.location=classpath:/application.yml",
                        "spring.flyway.enabled=false")
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withUserConfiguration(BootConfiguration.class)
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    var mvc = MockMvcBuilders.webAppContextSetup(context).build();
                    mvc.perform(get("/actuator/health")).andExpect(status().isNotFound());
                    mvc.perform(get("/actuator/metrics"))
                            .andExpect(status().isNotFound());
                    mvc.perform(get("/actuator")).andExpect(status().isNotFound());
                });
    }

    /** ダッシュボードのログインとパスワード再設定のチェーンを Web セキュリティの自動構成で有効にする。 */
    @Test
    void enablesDashboardWebSecurityWithBootAutoConfiguration() {
        dashboardContext().run(context -> {
            assertNull(context.getStartupFailure());
            var conditions = ConditionEvaluationReport.get(context.getBeanFactory())
                    .getConditionAndOutcomesBySource();
            assertTrue(conditions.get(ServletWebSecurityAutoConfiguration.class.getName()
                    + "$EnableWebSecurityConfiguration").isFullMatch());
            assertTrue(context.containsBean(BeanIds.SPRING_SECURITY_FILTER_CHAIN));
            assertEquals(2, context.getBeanNamesForType(SecurityFilterChain.class, false,
                    false).length);
        });
    }

    /**
     * 未ログイン時にログイン画面へは進め、健康情報登録画面はリダイレクトされることを確認する。
     */
    @Test
    void requiresAuthenticationForTheHealthInfoForm() {
        new WebApplicationContextRunner()
                .withConfiguration(
                        AutoConfigurations.of(ServletWebSecurityAutoConfiguration.class))
                .withUserConfiguration(SecurityFixture.class)
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    var filters = context.getBean("springSecurityFilterChain",
                            FilterChainProxy.class);
                    var chain = new MockFilterChain();
                    filters.doFilter(request("/login"), new MockHttpServletResponse(),
                            chain);
                    assertNotNull(chain.getRequest());

                    var response = new MockHttpServletResponse();
                    filters.doFilter(request("/healthinfo/input"), response,
                            new MockFilterChain());
                    assertEquals("no-referrer", response.getHeader("Referrer-Policy"));
                    assertEquals("camera=(), microphone=(), geolocation=()",
                            response.getHeader("Permissions-Policy"));
                    assertEquals(302, response.getStatus());
                    assertTrue(response.getRedirectedUrl().endsWith("/login"));
                });
    }

    /**
     * 両チェーンの公開・認証要求・CSRF拒否でCSPの切替と共通ヘッダーを確認する。
     *
     * @param reportOnly
     *     CSP違反を事前確認する場合はtrue
     */
    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    void writesHeadersForBothChains(boolean reportOnly) {
        new WebApplicationContextRunner()
                .withPropertyValues("dashboard.csp.report-only=" + reportOnly)
                .withConfiguration(AutoConfigurations.of(ServletWebSecurityAutoConfiguration.class))
                .withUserConfiguration(SecurityFixture.class)
                .run(context -> {
                    var filters = context.getBean("springSecurityFilterChain", FilterChainProxy.class);
                    var redirect = new MockHttpServletResponse();
                    filters.doFilter(request("/healthinfo/input"), redirect, new MockFilterChain());
                    assertEquals(302, redirect.getStatus());
                    assertSecurityHeaders(redirect, reportOnly);
                    assertNull(redirect.getHeader("Strict-Transport-Security"));
                    for (String path : new String[] { "/login", "/healthinfo/input", "/accountrecovery/index" }) {
                        var request = request(path);
                        request.setServerName("dashboard.example.test");
                        request.setRemoteAddr("10.0.1.5");
                        request.addHeader("Host", "dashboard.example.test");
                        request.addHeader("X-Forwarded-Proto", "https");
                        request.addHeader("X-Forwarded-Port", "443");
                        request.addHeader("X-Forwarded-For", "192.0.2.35");
                        request.setMethod("POST");
                        var response = new MockHttpServletResponse();
                        var alb = DashboardConfig.albRequestFilter("dashboard.example.test",
                                new String[] { "10.0.1.0/24" });
                        alb.doFilter(request, response,
                                (req, res) -> filters.doFilter(req, res, new MockFilterChain()));
                        assertEquals(403, response.getStatus());
                        assertSecurityHeaders(response, reportOnly);
                        assertEquals("max-age=86400",
                                response.getHeader("Strict-Transport-Security"));
                    }
                    var plain = new MockHttpServletResponse();
                    filters.doFilter(request("/login"), plain, new MockFilterChain());
                    assertSecurityHeaders(plain, reportOnly);
                    assertNull(plain.getHeader("Strict-Transport-Security"));
                });
    }

    /**
     * DBスキーマに依存しない画面構成の検証用に、Flywayを無効化してSpring Bootの自動構成を読み込む。
     *
     * @return 外部サービスに依存する Bean の初期化を遅らせたテスト用コンテキスト
     */
    private WebApplicationContextRunner dashboardContext() {
        return new WebApplicationContextRunner()
                .withUserConfiguration(DashboardConfig.class, BootConfiguration.class)
                .withPropertyValues("spring.flyway.enabled=false", "spring.profiles.active=local")
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withInitializer(context -> context.getBeanFactory()
                        .setConversionService(new ApplicationConversionService()))
                .withInitializer(context -> context.addBeanFactoryPostProcessor(
                        factory -> Arrays.stream(factory.getBeanDefinitionNames())
                                .map(factory::getBeanDefinition)
                                .forEach(definition -> definition.setLazyInit(true))));
    }

    /**
     * 成功、リダイレクト、拒否のいずれでも共通の保護が有効なことを確認する。
     *
     * @param response
     *     セキュリティチェーンを通過した応答
     * @param reportOnly
     *     CSPの事前検証時はtrue
     */
    private void assertSecurityHeaders(MockHttpServletResponse response, boolean reportOnly) {
        String header = "Content-Security-Policy";
        String preview = header + "-Report-Only";
        assertEquals("default-src 'none'; script-src 'self'; style-src 'self'; "
                + "img-src 'self'; connect-src 'self'; object-src 'none'; "
                + "base-uri 'none'; frame-ancestors 'none'; form-action 'self'",
                response.getHeader(reportOnly ? preview : header));
        assertNull(response.getHeader(reportOnly ? header : preview));
        assertEquals("no-referrer", response.getHeader("Referrer-Policy"));
        assertEquals("camera=(), microphone=(), geolocation=()", response.getHeader("Permissions-Policy"));
        assertEquals("DENY", response.getHeader("X-Frame-Options"));
        assertEquals("nosniff", response.getHeader("X-Content-Type-Options"));
        assertTrue(response.getHeader("Cache-Control").contains("no-store"));
    }

    /**
     * パスマッチャーが処理するGETリクエストを作成する。
     *
     * @param path
     *     アプリケーション内の画面URL
     * @return セキュリティチェーンに渡すGETリクエスト
     */
    private MockHttpServletRequest request(String path) {
        return new MockHttpServletRequest("GET", path);
    }

    /**
     * ダッシュボードの起動時と同じ自動構成をテスト用コンテキストで有効にする。
     *
     * @version 1.0.0
     */
    @TestConfiguration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    public static class BootConfiguration {
    }

    /**
     * ダッシュボードのセキュリティ設定を外部依存なしで組み立てる。
     *
     * @version 1.0.0
     */
    @TestConfiguration(proxyBeanMethods = false)
    @Import({ DashboardAuthenticationSuccessHandler.class, SessionComponent.class })
    public static class SecurityFixture {

        /**
         * 回復画面のヘッダーを通常チェーンと同じ構成で検証する。
         *
         * @param http
         *     回復チェーンの設定
         * @param reportOnly
         *     CSPの事前検証設定
         * @return 回復専用チェーン
         * @throws Exception
         *     チェーンの構築に失敗した場合
         */
        @Bean
        @Order(1)
        SecurityFilterChain recoveryFilters(HttpSecurity http,
                @Value("${dashboard.csp.report-only:false}") boolean reportOnly) throws Exception {
            return new DashboardConfig(null, null, reportOnly).recoverySecurityFilterChain(http);
        }

        /**
         * 実際のダッシュボード構成メソッドにテスト用の認証依存を渡す。
         *
         * @param http
         *     Spring Securityの構成ビルダー
         * @param successHandler
         *     セッションに認証済みの利用者を保存するハンドラー
         * @param reportOnly
         *     CSPの事前検証設定
         * @return 認証と公開URLの規則を持つフィルターチェーン
         * @throws Exception
         *     フィルターチェーンの構築に失敗した場合
         */
        @Bean
        SecurityFilterChain securityFilterChain(HttpSecurity http,
                DashboardAuthenticationSuccessHandler successHandler,
                @Value("${dashboard.csp.report-only:false}") boolean reportOnly) throws Exception {
            return new DashboardConfig(null, null, reportOnly).securityFilterChain(http,
                    mock(DashboardAuthenticationProvider.class),
                    successHandler,
                    new DashboardAuthenticationFailureHandler(null));
        }
    }
}
