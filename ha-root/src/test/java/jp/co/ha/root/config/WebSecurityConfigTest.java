package jp.co.ha.root.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.Filter;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.condition.ConditionEvaluationReport;
import org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.config.BeanIds;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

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
     * 自動構成で有効になった認証チェーンを使い、疎通確認と保護対象のアクセス条件を検証する。
     */
    @Test
    void allowsHealthCheckAndRequiresAuthenticationForProtectedEndpoint() {
        var signingKey = Jwts.SIG.HS256.key().build();
        var keyProvider = mock(JwtSigningKeyProvider.class);
        when(keyProvider.get()).thenReturn(signingKey);
        var properties = new ApplicationProperties();
        properties.setFrontUrl("https://front.example.test");

        new WebApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(WebMvcAutoConfiguration.class,
                        ServletWebSecurityAutoConfiguration.class))
                .withUserConfiguration(WebSecurityConfig.class, SecurityEndpoint.class)
                .withBean("authService", UserDetailsService.class, () -> mock(UserDetailsService.class))
                .withBean("passwordEncoderImpl", PasswordEncoder.class, () -> mock(PasswordEncoder.class))
                .withBean(ApplicationProperties.class, () -> properties)
                .withInitializer(context -> context.getBeanFactory()
                        .registerSingleton("jwtSigningKeyProvider", keyProvider))
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    var conditions = ConditionEvaluationReport.get(context.getBeanFactory())
                            .getConditionAndOutcomesBySource();
                    assertTrue(conditions.get(ServletWebSecurityAutoConfiguration.class.getName()
                            + "$EnableWebSecurityConfiguration").isFullMatch());
                    var mvc = MockMvcBuilders.webAppContextSetup(context)
                            .addFilters(context.getBean(BeanIds.SPRING_SECURITY_FILTER_CHAIN, Filter.class))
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
                });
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
