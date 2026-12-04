package jp.co.ha.dashboard.config;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.SecurityFilterChain;

import jp.co.ha.dashboard.login.auth.DashboardAuthenticationFailureHandler;
import jp.co.ha.dashboard.login.auth.DashboardAuthenticationProvider;
import jp.co.ha.dashboard.login.auth.DashboardAuthenticationSuccessHandler;

/**
 * ダッシュボードで公開する画面と認証が必要な画面の境界を検証する。
 *
 * @version 1.0.0
 */
public class DashboardConfigTest {

    /**
     * 未ログイン時にログイン画面へは進め、健康情報登録画面はリダイレクトされることを確認する。
     */
    @Test
    void requiresAuthenticationForTheHealthInfoForm() {
        new WebApplicationContextRunner().withUserConfiguration(SecurityFixture.class)
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    var filters = context.getBean("springSecurityFilterChain", FilterChainProxy.class);
                    var chain = new MockFilterChain();
                    filters.doFilter(request("/login"), new MockHttpServletResponse(), chain);
                    assertNotNull(chain.getRequest());

                    var response = new MockHttpServletResponse();
                    filters.doFilter(request("/healthinfo/input"), response, new MockFilterChain());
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
     * ダッシュボードのセキュリティ設定を外部依存なしで組み立てる。
     *
     * @version 1.0.0
     */
    @Configuration(proxyBeanMethods = false)
    @EnableWebSecurity
    public static class SecurityFixture {

        /**
         * 実際のダッシュボード構成メソッドにテスト用の認証依存を渡す。
         *
         * @param http
         *     Spring Securityの構成ビルダー
         * @return 認証と公開URLの規則を持つフィルターチェーン
         * @throws Exception
         *     フィルターチェーンの構築に失敗した場合
         */
        @Bean
        SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
            return new DashboardConfig().securityFilterChain(http,
                    mock(DashboardAuthenticationProvider.class),
                    new DashboardAuthenticationSuccessHandler(),
                    new DashboardAuthenticationFailureHandler());
        }
    }
}
