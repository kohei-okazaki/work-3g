package jp.co.ha.root.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.Filter;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.DelegatingWebMvcConfiguration;

import io.jsonwebtoken.Jwts;

/**
 * 管理者APIの認証要件とフロントエンドに返すCORS設定を検証する。
 *
 * @version 1.0.0
 */
public class WebSecurityConfigTest {

    /**
     * CORSで設定済みフロントのオリジンと認証レスポンスヘッダーを許可する。
     */
    @Test
    void permitsConfiguredFrontEndAndExposesAuthorizationHeader() {
        ApplicationProperties properties = new ApplicationProperties();
        properties.setFrontUrl("https://front.example.test");
        WebSecurityConfig configuration = new WebSecurityConfig();
        ReflectionTestUtils.setField(configuration, "applicationProperties", properties);

        var cors = configuration.corsConfigurationSource().getCorsConfiguration(
                new MockHttpServletRequest("OPTIONS", "/api/root/healthcheck"));

        assertNotNull(cors);
        assertEquals(List.of("https://front.example.test"), cors.getAllowedOrigins());
        assertEquals(List.of("*"), cors.getAllowedHeaders());
        assertEquals(List.of("*"), cors.getAllowedMethods());
        assertEquals(List.of(HttpHeaders.AUTHORIZATION), cors.getExposedHeaders());
        assertTrue(cors.getAllowCredentials());
    }

    /**
     * 認証フィルターチェーンを使い、疎通確認と保護対象のアクセス条件を比較する。
     *
     * @throws Exception
     *     テスト用のHTTPリクエストに失敗した場合
     */
    @Test
    void allowsHealthCheckAndRequiresAuthenticationForProtectedEndpoint() throws Exception {
        try (var beans = new AnnotationConfigApplicationContext();
                var web = new AnnotationConfigWebApplicationContext()) {
            beans.registerBean("authService", UserDetailsService.class,
                    () -> mock(UserDetailsService.class));
            beans.registerBean("passwordEncoderImpl", PasswordEncoder.class,
                    () -> mock(PasswordEncoder.class));
            var signingKey = Jwts.SIG.HS256.key().build();
            var keyProvider = mock(JwtSigningKeyProvider.class);
            when(keyProvider.get()).thenReturn(signingKey);
            beans.getBeanFactory().registerSingleton("jwtSigningKeyProvider", keyProvider);
            beans.registerBean(ApplicationProperties.class, () -> {
                ApplicationProperties properties = new ApplicationProperties();
                properties.setFrontUrl("https://front.example.test");
                return properties;
            });
            beans.refresh();
            web.setParent(beans);
            web.setServletContext(new MockServletContext());
            web.register(DelegatingWebMvcConfiguration.class, WebSecurityConfig.class,
                    SecurityEndpoint.class);
            web.refresh();
            var mvc = MockMvcBuilders.webAppContextSetup(web)
                    .addFilters(web.getBean("springSecurityFilterChain", Filter.class))
                    .build();

            mvc.perform(get("/api/root/healthcheck")).andExpect(status().isOk());
            mvc.perform(get("/api/root/roles")).andExpect(status().isForbidden());

            String withoutSubject = Jwts.builder().id("subjectless-token")
                    .signWith(signingKey).compact();
            mvc.perform(get("/api/root/roles")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + withoutSubject))
                    .andExpect(status().isForbidden());

            String withSubject = Jwts.builder().subject("42").signWith(signingKey).compact();
            mvc.perform(get("/api/root/roles")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + withSubject))
                    .andExpect(status().isOk());
        }
    }

    /**
     * 認証チェーンの判定後に応答するテスト用のエンドポイントを提供する。
     *
     * @version 1.0.0
     */
    @RestController
    public static class SecurityEndpoint {

        /**
         * 疎通確認と保護対象で同じ成功レスポンスを返す。
         *
         * @return テスト用のレスポンス本文
         */
        @GetMapping({ "/api/root/healthcheck", "/api/root/roles" })
        public String respond() {
            return "available";
        }
    }
}
