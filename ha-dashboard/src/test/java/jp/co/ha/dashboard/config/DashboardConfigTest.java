package jp.co.ha.dashboard.config;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.autoproxy.AbstractAutoProxyCreator;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionEvaluationReport;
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

/**
 * ダッシュボードの認証境界と Spring Boot による構成を検証する。
 *
 * @version 1.0.0
 */
public class DashboardConfigTest {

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

    /** 未ログインのブラウザーに、設定ファイルで指定した URL から共通 CSS を配信できることを確認する。 */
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
                    byte[] css = new ClassPathResource("static/css/mobile.css")
                            .getContentAsByteArray();
                    mvc.perform(get("/static/css/mobile.css"))
                            .andExpect(status().isOk())
                            .andExpect(content().contentTypeCompatibleWith("text/css"))
                            .andExpect(content().bytes(css));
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

    /** ダッシュボードのログインとアカウント回復のチェーンを Web セキュリティの自動構成で有効にする。 */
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
     * DBスキーマに依存しない画面構成の検証用に、Flywayを無効化してSpring Bootの自動構成を読み込む。
     *
     * @return 外部サービスに依存する Bean の初期化を遅らせたテスト用コンテキスト
     */
    private WebApplicationContextRunner dashboardContext() {
        return new WebApplicationContextRunner()
                .withUserConfiguration(DashboardConfig.class, BootConfiguration.class)
                .withPropertyValues("spring.flyway.enabled=false")
                .withInitializer(context -> context.addBeanFactoryPostProcessor(
                        factory -> Arrays.stream(factory.getBeanDefinitionNames())
                                .map(factory::getBeanDefinition)
                                .forEach(definition -> definition.setLazyInit(true))));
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
                    assertEquals(302, response.getStatus());
                    assertTrue(response.getRedirectedUrl().endsWith("/login"));
                });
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
         * 実際のダッシュボード構成メソッドにテスト用の認証依存を渡す。
         *
         * @param http
         *     Spring Securityの構成ビルダー
         * @param successHandler
         *     セッションに認証済みの利用者を保存するハンドラー
         * @return 認証と公開URLの規則を持つフィルターチェーン
         * @throws Exception
         *     フィルターチェーンの構築に失敗した場合
         */
        @Bean
        SecurityFilterChain securityFilterChain(HttpSecurity http,
                DashboardAuthenticationSuccessHandler successHandler) throws Exception {
            return new DashboardConfig(null, null).securityFilterChain(http,
                    mock(DashboardAuthenticationProvider.class),
                    successHandler,
                    new DashboardAuthenticationFailureHandler(null));
        }
    }
}
