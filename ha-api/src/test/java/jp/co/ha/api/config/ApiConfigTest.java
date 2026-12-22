package jp.co.ha.api.config;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CsrfFilter;

/**
 * API用フィルターチェーンのルーティングとフィルター設定を検証する。
 *
 * @version 1.0.0
 */
public class ApiConfigTest {

    /**
     * 管理 API 用の依存関係を継承しても、健康管理 API の POST に
     * Bearer 認証、フォームログイン、CSRF フィルターが適用されないことを確認する。
     */
    @Test
    void omitsFormLoginAndCsrfFiltersForApiRequests() {
        new WebApplicationContextRunner().withUserConfiguration(SecurityFixture.class)
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    SecurityFilterChain chain = context.getBean(SecurityFilterChain.class);
                    var request = new MockHttpServletRequest("POST", "/api/4/healthinfo");
                    assertTrue(chain.matches(request));
                    assertTrue(chain.getFilters().stream()
                            .noneMatch(BearerTokenAuthenticationFilter.class::isInstance));
                    assertTrue(chain.getFilters().stream().noneMatch(CsrfFilter.class::isInstance));
                    assertTrue(chain.getFilters().stream()
                            .noneMatch(UsernamePasswordAuthenticationFilter.class::isInstance));

                    var filters = context.getBean("springSecurityFilterChain", FilterChainProxy.class);
                    var downstream = new MockFilterChain();
                    filters.doFilter(request, new MockHttpServletResponse(), downstream);
                    assertNotNull(downstream.getRequest());
                });
    }

    /** ALB 専用ポートだけで HSTS を返し、内部 API と監視にはセッションを作らない。 */
    @Test
    void separatesAlbAndInternalTraffic() {
        var config = new ApiConfig();
        var factory = new TomcatServletWebServerFactory(80);
        config.albConnector(8081).customize(factory);
        assertEquals(80, factory.getPort());
        assertEquals(8081, factory.getAdditionalConnectors().getFirst().getPort());
        var alb = config.albRequestFilter("api.example.test", new String[] { "10.0.1.0/24" }, 8081);
        new WebApplicationContextRunner().withUserConfiguration(SecurityFixture.class)
                .run(context -> {
                    var security = context.getBean(FilterChainProxy.class);
                    for (int port : new int[] { 80, 8081 }) {
                        var request = new MockHttpServletRequest("POST", "/api/4/healthinfo");
                        request.setLocalPort(port);
                        request.setRemoteAddr("10.0.1.8");
                        request.setServerName("api.example.test");
                        request.addHeader("Host", "api.example.test");
                        request.addHeader("X-Forwarded-Proto", "https");
                        request.addHeader("X-Forwarded-Port", "443");
                        request.addHeader("X-Forwarded-For", "192.0.2.57");
                        var response = new MockHttpServletResponse();
                        var downstream = new MockFilterChain();
                        alb.doFilter(request, response, (req, res) -> security.doFilter(req, res, downstream));
                        assertNotNull(downstream.getRequest());
                        assertEquals(port == 8081, downstream.getRequest().isSecure());
                        assertEquals(port == 8081 ? "max-age=86400" : null,
                                response.getHeader("Strict-Transport-Security"));
                        assertNull(request.getSession(false));
                    }
                    var health = new MockHttpServletRequest("GET", "/actuator/health/liveness");
                    health.setLocalPort(8081);
                    var chain = new MockFilterChain();
                    alb.doFilter(health, new MockHttpServletResponse(), chain);
                    assertNotNull(chain.getRequest());
                });
    }

    /**
     * データソースや外部接続を組み立てず、APIのフィルターチェーンだけを読み込む構成。
     *
     * @version 1.0.0
     */
    @TestConfiguration(proxyBeanMethods = false)
    @EnableWebSecurity
    public static class SecurityFixture {

        /**
         * テスト専用の認証プロバイダーに依存せず、本番の設定からフィルターチェーンを構築する。
         *
         * @param http
         *     Spring Securityのビルダー
         * @return APIのフィルターチェーン
         * @throws Exception
         *     フィルターチェーンの構築に失敗した場合
         */
        @Bean
        SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
            return new ApiConfig().securityFilterChain(http);
        }
    }
}
