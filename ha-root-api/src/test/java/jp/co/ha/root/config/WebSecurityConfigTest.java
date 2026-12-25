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
import java.util.Optional;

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
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.config.PasswordConfig;
import jp.co.ha.business.user.service.RootUserQueryService;
import jp.co.ha.db.dto.CompositeRootUserInfo;
import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.root.contents.auth.RootSession;
import jp.co.ha.root.contents.auth.controller.SessionApiController;
import jp.co.ha.root.contents.auth.service.impl.AuthServiceImpl;
import jp.co.ha.root.contents.auth.service.impl.SessionApiServiceImpl;
import tools.jackson.databind.ObjectMapper;

/**
 * 管理者APIの認証要件とフロントエンドに返すCORS設定を検証する。
 *
 * @version 1.0.0
 */
public class WebSecurityConfigTest {

    /** アプリケーション起動テストからテスト用構成を隔離するプロファイル。 */
    private static final String FIXTURE_PROFILE = "root-security-test";

    /** 管理画面のテスト用オリジン */
    private static final String FRONT = "https://front.example.test";
    /** テスト用のログイン要求 */
    private static final String LOGIN = """
            {"seq_login_id":42,"password":"test-password"}
            """;

    /**
     * ログイン前の CSRF 保護と、ログイン中も必要な更新権限を検証する。
     */
    @Test
    void requiresCsrfEvenBeforeLogin() {
        contextRunner().run(context -> {
            var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
            for (String path : List.of("/api/root/login", "/api/root/user", "/api/root/logout")) {
                mvc.perform(post(path)).andExpect(status().isForbidden())
                        .andExpect(result -> assertNull(result.getHandler()));
            }
            mvc.perform(get("/api/root/session")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.csrf_token").isNotEmpty())
                    .andExpect(jsonPath("$.seq_login_id").doesNotExist())
                    .andExpect(jsonPath("$.roles").isEmpty())
                    .andExpect(header().string(HttpHeaders.CACHE_CONTROL,
                            org.hamcrest.Matchers.containsString("no-store")));
            var reader = user("42").authorities(new SimpleGrantedAuthority("01"));
            var writer = user("42").authorities(new SimpleGrantedAuthority("02"));
            for (String path : List.of("/api/root/top", "/api/root/dashboard_user",
                    "/api/root/top/dashboard_user", "/api/root/top/healthinfo", "/api/root/top/apidata",
                    "/api/root/top/summary", "/api/root/top/recent", "/api/root/inquiry/notice")) {
                mvc.perform(get(path).with(reader)).andExpect(status().isOk());
                mvc.perform(get(path).with(writer)).andExpect(status().isForbidden());
            }
            for (var operation : List.of(post("/api/root/news"), put("/api/root/dashboard_user/1"),
                    delete("/api/root/note/2"))) {
                mvc.perform(operation.with(writer)).andExpect(status().isForbidden());
                mvc.perform(operation.with(reader).with(csrf())).andExpect(status().isForbidden());
                mvc.perform(operation.with(writer).with(csrf())).andExpect(status().isOk());
            }
            mvc.perform(get("/api/root/unknown").with(reader)).andExpect(status().isForbidden());
            mvc.perform(get("/api/root/logout").with(reader)).andExpect(status().isForbidden());
            mvc.perform(get("/actuator/env").with(reader)).andExpect(status().isForbidden());
        });
    }

    /**
     * プリフライトは許可したオリジン・メソッド・ヘッダーだけを通す。
     */
    @Test
    void limitsCredentialedCors() {
        contextRunner().run(context -> {
            var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
            mvc.perform(options("/api/root/news/1").header(HttpHeaders.ORIGIN, FRONT)
                    .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "PUT")
                    .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Content-Type,X-CSRF-TOKEN"))
                    .andExpect(status().isOk())
                    .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONT))
                    .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"))
                    .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, "GET,POST,PUT,DELETE"))
                    .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, "Content-Type, X-CSRF-TOKEN"))
                    .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
                    .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS));
            mvc.perform(options("/api/root/login").header(HttpHeaders.ORIGIN, "https://other.example.test")
                    .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                    .andExpect(status().isForbidden())
                    .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS));
            mvc.perform(get("/api/root/session").header(HttpHeaders.ORIGIN, "https://other.example.test"))
                    .andExpect(status().isForbidden())
                    .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
            for (String method : List.of("POST", "PATCH")) {
                mvc.perform(options("/api/root/login").header(HttpHeaders.ORIGIN, FRONT)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, method)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS,
                                method.equals("POST") ? "Authorization" : "Content-Type"))
                        .andExpect(status().isForbidden());
            }
        });
    }

    /**
     * ヘルスチェックは公開し、旧 Bearer ヘッダー単独では認証しない。
     */
    @Test
    void exposesHealthButRejectsBearerAndMissingSessions() {
        contextRunner().run(context -> {
            assertNull(context.getStartupFailure());
            AvailabilityChangeEvent.publish(context, LivenessState.CORRECT);
            AvailabilityChangeEvent.publish(context, ReadinessState.ACCEPTING_TRAFFIC);
            var conditions = ConditionEvaluationReport.get(context.getBeanFactory())
                    .getConditionAndOutcomesBySource();
            assertTrue(conditions.get(ServletWebSecurityAutoConfiguration.class.getName()
                    + "$EnableWebSecurityConfiguration").isFullMatch());
            var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
            for (String path : List.of("/actuator/health", "/actuator/health/liveness")) {
                mvc.perform(get(path).accept(MediaType.APPLICATION_JSON))
                        .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"))
                        .andExpect(jsonPath("$.components").doesNotExist())
                        .andExpect(jsonPath("$.details").doesNotExist());
            }
            for (String path : List.of("/api/root/top", "/api/root/dashboard_user",
                    "/api/root/top/dashboard_user", "/api/root/top/healthinfo", "/api/root/top/apidata",
                    "/api/root/top/summary", "/api/root/top/recent", "/api/root/inquiry/notice",
                    "/api/root/note", "/api/root/apidata",
                    "/actuator/env", "/actuator/metrics", "/api/root/user/42", "/api/root/roles")) {
                for (var request : List.of(get(path), get(path).header(HttpHeaders.AUTHORIZATION, "Bearer old"),
                        get(path).header(HttpHeaders.AUTHORIZATION, "Basic test"))) {
                    mvc.perform(request).andExpect(status().isUnauthorized())
                            .andExpect(content().string("")).andExpect(unauthenticated())
                            .andExpect(header().doesNotExist(HttpHeaders.AUTHORIZATION))
                            .andExpect(result -> assertNull(result.getHandler()));
                }
            }
            verifyNoInteractions(context.getBean(RootUserQueryService.class));
        });
    }

    /**
     * 認証時のセッションID変更、CSRFの再発行、権限の再照合とログアウトを実際のチェーンで検証する。
     */
    @Test
    void rotatesSessionAndCsrfAndInvalidatesOnLogout() {
        contextRunner().run(context -> {
            var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
            var rootUserQueryService = context.getBean(RootUserQueryService.class);
            var rootLoginInfo = new RootLoginInfo();
            rootLoginInfo.setSeqRootLoginInfoId(42L);
            rootLoginInfo.setPassword(context.getBean(PasswordEncoder.class).encode("test-password"));
            rootLoginInfo.setPasswordExpire(LocalDate.MAX);
            rootLoginInfo.setDeleteFlag(false);
            when(rootUserQueryService.findById(42L)).thenReturn(Optional.of(rootLoginInfo));
            var role = new CompositeRootUserInfo(42L, 1L, 2L, false, rootLoginInfo.getPassword(),
                    LocalDate.MAX, null, "01", "照会", null, null);
            when(rootUserQueryService.findWithRolesById(42L)).thenReturn(List.of(role));

            var session = new MockHttpSession();
            String before = session.getId();
            String token = csrfToken(mvc, session);
            for (String invalid : List.of("{", LOGIN.replace("test-password", "wrong"))) {
                mvc.perform(post("/api/root/login").session(session).header("X-CSRF-TOKEN", token)
                        .contentType(MediaType.APPLICATION_JSON).content(invalid))
                        .andExpect(status().isUnauthorized()).andExpect(unauthenticated())
                        .andExpect(header().doesNotExist(HttpHeaders.AUTHORIZATION))
                        .andExpect(content().string(""));
            }
            mvc.perform(post("/api/root/login").session(session).header("X-CSRF-TOKEN", token)
                    .with(request -> {
                        request.setRequestedSessionId(before);
                        request.setRequestedSessionIdValid(true);
                        return request;
                    })
                    .header(HttpHeaders.ORIGIN, FRONT).contentType(MediaType.APPLICATION_JSON).content(LOGIN))
                    .andExpect(status().isOk()).andExpect(content().string(""))
                    .andExpect(header().doesNotExist(HttpHeaders.AUTHORIZATION))
                    .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS));
            assertFalse(before.equals(session.getId()));
            mvc.perform(get("/api/root/session").session(session))
                    .andExpect(jsonPath("$.seq_login_id").value("42"))
                    .andExpect(jsonPath("$.roles[0].value").value("01"))
                    .andExpect(jsonPath("$.roles[0].label").value("照会"))
                    .andExpect(jsonPath("$.password").doesNotExist());
            mvc.perform(get("/api/root/top").session(session))
                    .andExpect(status().isOk()).andExpect(content().string("42"));
            mvc.perform(post("/api/root/logout").session(session).header("X-CSRF-TOKEN", token))
                    .andExpect(status().isForbidden());
            assertFalse(session.isInvalid());
            String current = csrfToken(mvc, session);
            var writer = new CompositeRootUserInfo(42L, 1L, 2L, false, rootLoginInfo.getPassword(),
                    LocalDate.MAX, null, "02", "登録", null, null);
            when(rootUserQueryService.findWithRolesById(42L)).thenReturn(List.of(role, writer));
            mvc.perform(put("/api/root/dashboard_user/1").session(session)
                    .header(HttpHeaders.ORIGIN, FRONT).header("X-CSRF-TOKEN", token))
                    .andExpect(status().isForbidden()).andExpect(result -> assertNull(result.getHandler()));
            mvc.perform(put("/api/root/dashboard_user/1").session(session)
                    .header(HttpHeaders.ORIGIN, FRONT).header("X-CSRF-TOKEN", current))
                    .andExpect(status().isOk()).andExpect(content().string("ok"))
                    .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONT));
            mvc.perform(post("/api/root/logout").session(session).header("X-CSRF-TOKEN", current))
                    .andExpect(status().isNoContent())
                    .andExpect(cookie().maxAge("ROOTSESSION", 0))
                    .andExpect(cookie().path("ROOTSESSION", "/api/root"));
            assertTrue(session.isInvalid());
            mvc.perform(get("/api/root/top")).andExpect(status().isUnauthorized());
        });
    }

    /**
     * 絶対期限と削除後の再認証を検証する。
     */
    @Test
    void expiresSessionsBeforeDispatch() {
        contextRunner().run(context -> {
            var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
            var rootUserQueryService = context.getBean(RootUserQueryService.class);
            for (Instant expiresAt : List.of(Instant.now(), Instant.MAX)) {
                var principal = new RootSession(42L, expiresAt, "outdated");
                var auth = UsernamePasswordAuthenticationToken
                        .authenticated(principal, null, List.of(new SimpleGrantedAuthority("01")));
                mvc.perform(get("/api/root/top").with(authentication(auth)))
                        .andExpect(status().isUnauthorized()).andExpect(unauthenticated());
            }
            verify(rootUserQueryService).findWithRolesById(42L);
        });
    }

    /**
     * 画面が受け取るマスク済みトークンを取り出す。
     *
     * @param mvc
     *     管理 API クライアント
     * @param session
     *     使用中のセッション
     * @return 送信用 CSRF トークン
     * @throws Exception
     *     セッション情報の取得に失敗した場合
     */
    private String csrfToken(MockMvc mvc, MockHttpSession session) throws Exception {
        var result = mvc.perform(get("/api/root/session").session(session)).andExpect(status().isOk())
                .andReturn();
        return new ObjectMapper().readTree(result.getResponse().getContentAsByteArray())
                .get("csrf_token").asString();
    }

    /**
     * DB 検索部分を置き換えた管理 API を起動する。
     *
     * @return セキュリティ検証用のコンテキスト
     */
    private WebApplicationContextRunner contextRunner() {
        return new WebApplicationContextRunner()
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withUserConfiguration(AutoConfigurationFixture.class, PasswordConfig.class,
                        WebSecurityConfig.class, SecurityEndpoint.class, SessionApiController.class,
                        SessionApiServiceImpl.class, AuthServiceImpl.class)
                .withPropertyValues("spring.flyway.enabled=false", "spring.sql.init.mode=never",
                        "front.url=" + FRONT, "front.news.page=10", "front.note.page=10",
                        "front.account.page=10", "front.api.page=10", "front.healthinfo.page=10",
                        "front.inquiry.page=10", "front.job.page=10")
                .withBean(RootUserQueryService.class, () -> mock(RootUserQueryService.class))
                .withInitializer(context -> context.getEnvironment().addActiveProfile(FIXTURE_PROFILE));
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
        @GetMapping({ "/api/root/top", "/api/root/dashboard_user", "/api/root/top/dashboard_user",
                "/api/root/top/healthinfo", "/api/root/top/apidata", "/api/root/top/summary",
                "/api/root/top/recent", "/api/root/inquiry/notice" })
        public String respond(Authentication authentication) {
            return authentication.getName();
        }

        /**
         * 更新操作が認証・認可を通過したことを示す。
         *
         * @return 成功レスポンス
         */
        @RequestMapping({
                "/api/root/news", "/api/root/dashboard_user/1", "/api/root/note/2" })
        public String change() {
            return "ok";
        }
    }
}
