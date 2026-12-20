package jp.co.ha.root.config;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import jakarta.servlet.Filter;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionEvaluationReport;
import org.springframework.boot.availability.AvailabilityChangeEvent;
import org.springframework.boot.availability.LivenessState;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.config.BeanIds;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.NoHandlerFoundException;

import jp.co.ha.business.config.PasswordConfig;
import jp.co.ha.root.contents.auth.AuthInfo;

/**
 * 管理者APIの認証要件とフロントエンドに返すCORS設定を検証する。
 *
 * @version 1.0.0
 */
public class WebSecurityConfigTest {

    /** アプリケーション起動テストからテスト用構成を隔離するプロファイル。 */
    private static final String FIXTURE_PROFILE = "root-security-test";

    /**
     * 保護された一覧と集計への認証失敗時に本文や認証情報を返さない。
     */
    @Test
    void rejectsUnauthenticatedAndExpiredRequestsBeforeDispatch() {
        var key = JwtConfigTest.newSigningKey();
        var provider = mock(JwtSigningKeyProvider.class);
        when(provider.get()).thenReturn(key);
        contextRunner(provider).run(context -> {
            var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity())
                    .build();
            long now = Instant.now().getEpochSecond();
            String expired = JwtConfigTest.sign(key, """
                    {"sub":"42","iat":%d,"exp":%d}
                    """.formatted(now - 7200, now - 3600));
            for (String path : List.of("/api/root/top", "/api/root/note",
                    "/api/root/apidata")) {
                for (var request : List.of(get(path),
                        get(path).header(HttpHeaders.AUTHORIZATION, "Bearer invalid"),
                        get(path).header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + expired))) {
                    mvc.perform(request)
                            .andExpect(status().isForbidden())
                            .andExpect(content().string(""))
                            .andExpect(header().doesNotExist(HttpHeaders.AUTHORIZATION))
                            .andExpect(result -> assertNull(result.getHandler()))
                            .andExpect(unauthenticated());
                }
            }
        });
    }

    /**
     * 管理者権限を要求するメソッドでは一般ユーザを拒否し、管理者のみ許可する。
     */
    @Test
    void distinguishesAuthenticatedUsersByMethodAuthority() {
        contextRunner(mock(JwtSigningKeyProvider.class)).run(context -> {
            var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity())
                    .build();
            mvc.perform(get("/api/root/privileged").with(user("reader").roles("USER")))
                    .andExpect(status().isForbidden())
                    .andExpect(content().string(""))
                    .andExpect(header().doesNotExist(HttpHeaders.AUTHORIZATION));
            mvc.perform(get("/api/root/privileged").with(user("operator").roles("ADMIN")))
                    .andExpect(status().isOk())
                    .andExpect(content().string("privileged"));
        });
    }

    /**
     * CORSで設定済みフロントのオリジンと認証レスポンスヘッダーを許可する。
     */
    @Test
    void permitsConfiguredFrontEndAndExposesAuthorizationHeader() {
        contextRunner(mock(JwtSigningKeyProvider.class)).run(context -> {
            assertNull(context.getStartupFailure());
            var configuration = context.getBean(WebSecurityConfig.class);
            var cors = configuration.corsConfigurationSource().getCorsConfiguration(
                    new MockHttpServletRequest("OPTIONS", "/actuator/health/liveness"));

            assertNotNull(cors);
            assertEquals(List.of("https://front.example.test"), cors.getAllowedOrigins());
            assertEquals(List.of("*"), cors.getAllowedHeaders());
            assertEquals(List.of("*"), cors.getAllowedMethods());
            assertEquals(List.of(HttpHeaders.AUTHORIZATION), cors.getExposedHeaders());
            assertTrue(cors.getAllowCredentials());
        });
    }

    /**
     * 自動構成された認証チェーンでログイン、ヘルスチェック、保護対象のアクセス条件を検証する。
     */
    @Test
    void allowsHealthCheckAndRequiresAuthenticationForProtectedEndpoint() {
        var signingKey = JwtConfigTest.newSigningKey();
        var keyProvider = mock(JwtSigningKeyProvider.class);
        when(keyProvider.get()).thenReturn(signingKey);

        contextRunner(keyProvider)
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    AvailabilityChangeEvent.publish(context, LivenessState.CORRECT);
                    AvailabilityChangeEvent.publish(context,
                            ReadinessState.ACCEPTING_TRAFFIC);
                    var conditions = ConditionEvaluationReport
                            .get(context.getBeanFactory())
                            .getConditionAndOutcomesBySource();
                    assertTrue(conditions
                            .get(ServletWebSecurityAutoConfiguration.class.getName()
                                    + "$EnableWebSecurityConfiguration")
                            .isFullMatch());
                    var mvc = MockMvcBuilders.webAppContextSetup(context)
                            .addFilters(context.getBean(
                                    BeanIds.SPRING_SECURITY_FILTER_CHAIN, Filter.class))
                            .build();

                    mvc.perform(get("/api/root/healthcheck"))
                            .andExpect(status().isForbidden());
                    mvc.perform(
                            get("/actuator/health").accept(MediaType.APPLICATION_JSON))
                            .andExpect(status().isOk())
                            .andExpect(jsonPath("$.status").value("UP"))
                            .andExpect(jsonPath("$.components").doesNotExist())
                            .andExpect(jsonPath("$.details").doesNotExist());
                    mvc.perform(get("/actuator/health/liveness")
                            .accept(MediaType.APPLICATION_JSON))
                            .andExpect(status().isOk())
                            .andExpect(jsonPath("$.status").value("UP"));
                    mvc.perform(get("/actuator/env")).andExpect(status().isForbidden());
                    mvc.perform(get("/actuator/metrics"))
                            .andExpect(status().isForbidden());
                    mvc.perform(get("/api/root/roles")).andExpect(status().isForbidden());
                    mvc.perform(get("/api/root/roles").header(HttpHeaders.AUTHORIZATION,
                            "Basic test"))
                            .andExpect(status().isForbidden());
                    verifyNoInteractions(keyProvider);

                    var account = new AuthInfo();
                    account.setSeqRootLoginInfoId(42L);
                    var encoder = context.getBean(PasswordEncoder.class);
                    account.setPassword(encoder.encode("test-password"));
                    account.setPasswordExpire(LocalDate.MAX);
                    account.setDeleteFlag(false);
                    var users = context.getBean("authService", UserDetailsService.class);
                    when(users.loadUserByUsername("42")).thenReturn(account);
                    mvc.perform(post("/api/root/login")
                            .contentType(MediaType.APPLICATION_JSON).content("{"))
                            .andExpect(status().isUnauthorized())
                            .andExpect(result -> assertNull(result.getResponse()
                                    .getHeader(HttpHeaders.AUTHORIZATION)));
                    for (String invalid : List.of("incorrect", "あ".repeat(24) + "x")) {
                        var rejected = mvc.perform(post("/api/root/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {"seq_login_id":42,"password":"%s"}
                                        """.formatted(invalid)))
                                .andExpect(status().isUnauthorized()).andReturn();
                        assertNull(rejected.getResponse()
                                .getHeader(HttpHeaders.AUTHORIZATION));
                        assertEquals("", rejected.getResponse().getContentAsString());
                    }

                    String authorization = mvc.perform(post("/api/root/login")
                            .header(HttpHeaders.ORIGIN, "https://front.example.test")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"seq_login_id":42,"password":"test-password"}
                                    """))
                            .andExpect(status().isOk())
                            .andExpect(result -> {
                                assertEquals("",
                                        result.getResponse().getContentAsString());
                                assertEquals("Authorization", result.getResponse()
                                        .getHeader(
                                                HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS));
                                assertNull(result.getRequest().getSession(false));
                            }).andReturn().getResponse()
                            .getHeader(HttpHeaders.AUTHORIZATION);
                    assertNotNull(authorization);
                    mvc.perform(get("/api/root/roles").header(HttpHeaders.AUTHORIZATION,
                            authorization))
                            .andExpect(status().isOk())
                            .andExpect(result -> assertEquals("42",
                                    result.getResponse().getContentAsString()));
                    mvc.perform(get("/api/root/roles")).andExpect(status().isForbidden());
                    mvc.perform(get("/api/root/privileged")
                            .header(HttpHeaders.AUTHORIZATION, authorization))
                            .andExpect(status().isForbidden());
                    mvc.perform(get("/actuator/env").header(HttpHeaders.AUTHORIZATION,
                            authorization))
                            .andExpect(status().isNotFound())
                            .andExpect(result -> assertInstanceOf(
                                    NoHandlerFoundException.class,
                                    result.getResolvedException()));
                    mvc.perform(get("/actuator/metrics/jvm.memory.used")
                            .header(HttpHeaders.AUTHORIZATION, authorization))
                            .andExpect(status().isNotFound());

                    mvc.perform(get("/api/root/healthcheck")
                            .header(HttpHeaders.AUTHORIZATION, authorization))
                            .andExpect(status().isNotFound());
                });
    }

    /**
     * 追加クレームからの権限付与を防ぎ、不正な JWT はコントローラの処理前に拒否する。
     */
    @Test
    void rejectsInvalidTokensAndDoesNotGrantClaimAuthorities() {
        var signingKey = JwtConfigTest.newSigningKey();
        var keyProvider = mock(JwtSigningKeyProvider.class);
        when(keyProvider.get()).thenReturn(signingKey);
        contextRunner(keyProvider)
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    var mvc = MockMvcBuilders.webAppContextSetup(context)
                            .addFilters(context.getBean(
                                    BeanIds.SPRING_SECURITY_FILTER_CHAIN, Filter.class))
                            .build();
                    long now = Instant.now().getEpochSecond();
                    String valid = """
                            {"sub":"42","iat":%d,"exp":%d,"scope":"admin","roles":["ADMIN"]}
                            """
                            .formatted(now, now + 3600);
                    String scoped = JwtConfigTest.sign(signingKey, valid);
                    mvc.perform(get("/api/root/roles").header(HttpHeaders.AUTHORIZATION,
                            "Bearer " + scoped))
                            .andExpect(status().isOk());
                    mvc.perform(get("/api/root/privileged")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + scoped))
                            .andExpect(status().isForbidden());
                    for (String token : List.of("malformed", "invalid token",
                            JwtConfigTest.sign(JwtConfigTest.newSigningKey(), valid),
                            JwtConfigTest.sign(signingKey, """
                                    {"iat":%d,"exp":%d}
                                    """.formatted(now, now + 3600)),
                            JwtConfigTest.sign(signingKey, """
                                    {"sub":"42","iat":%d,"exp":%d}
                                    """.formatted(now - 8 * 3600, now + 60)),
                            JwtConfigTest.sign(signingKey, """
                                    {"sub":"42","iat":%d,"exp":%d}
                                    """.formatted(now - 3600, now - 1)))) {
                        mvc.perform(get("/api/root/roles")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                                .andExpect(status().isForbidden())
                                .andExpect(result -> assertNull(result.getHandler()))
                                .andExpect(
                                        header().doesNotExist(HttpHeaders.AUTHORIZATION))
                                .andExpect(result -> assertEquals("",
                                        result.getResponse().getContentAsString()));
                    }
                });
    }

    /**
     * 管理者APIの設定ファイルを読み込み、テスト用の依存関係で認証とActuatorを構成する。
     *
     * @param keyProvider
     *     テスト用の署名鍵プロバイダー
     * @return Web コンテキストの起動設定
     */
    private WebApplicationContextRunner contextRunner(JwtSigningKeyProvider keyProvider) {
        return new WebApplicationContextRunner()
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withUserConfiguration(AutoConfigurationFixture.class,
                        WebSecurityConfig.class, SecurityEndpoint.class)
                .withPropertyValues("spring.flyway.enabled=false",
                        "spring.sql.init.mode=never")
                .withPropertyValues("front.url=https://front.example.test",
                        "front.news.page=10", "front.note.page=10",
                        "front.account.page=10",
                        "front.api.page=10", "front.healthinfo.page=10",
                        "front.inquiry.page=10", "front.job.page=10")
                .withBean("authService", UserDetailsService.class,
                        () -> mock(UserDetailsService.class))
                .withUserConfiguration(PasswordConfig.class)
                .withInitializer(context -> {
                    context.getEnvironment().addActiveProfile(FIXTURE_PROFILE);
                    context.getBeanFactory().registerSingleton("jwtSigningKeyProvider",
                            keyProvider);
                });
    }

    /**
     * テスト用のWebコンテキストでSpring Bootの自動構成と管理画面用設定を有効にする。
     *
     * @version 1.0.0
     */
    @TestConfiguration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @EnableConfigurationProperties(ApplicationProperties.class)
    @Profile(FIXTURE_PROFILE)
    public static class AutoConfigurationFixture {
    }

    /**
     * 認証チェーンの判定後に応答するテスト用のエンドポイントを提供する。
     *
     * @version 1.0.0
     */
    @RestController
    @Profile(FIXTURE_PROFILE)
    public static class SecurityEndpoint {

        /**
         * 認証済みの呼び出し元に成功レスポンスを返す。
         *
         * @param authentication
         *     検証済みの認証情報
         * @return 認証された管理者サイトユーザログイン情報ID
         */
        @GetMapping("/api/root/roles")
        public String respond(Authentication authentication) {
            assertTrue(authentication.getAuthorities().isEmpty());
            return (String) authentication.getPrincipal();
        }

        /**
         * テスト専用の権限制約により認可失敗時の応答を検証する。
         *
         * @return 権限を持つ場合のレスポンス本文
         */
        @PreAuthorize("hasAuthority('SCOPE_admin') or hasRole('ADMIN')")
        @GetMapping("/api/root/privileged")
        public String privileged() {
            return "privileged";
        }
    }
}
