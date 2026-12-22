package jp.co.ha.root.config;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ProxySelector;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import jp.co.ha.business.user.service.RootUserQueryService;
import jp.co.ha.db.dto.CompositeRootUserInfo;
import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.root.Application;
import jp.co.ha.root.contents.news.controller.NewsListApiController;
import tools.jackson.databind.ObjectMapper;

/**
 * 管理者APIの起動構成で管理画面用設定と利用先の一覧コントローラーが登録されることを検証する。
 *
 * @version 1.0.0
 */
@SpringBootTest(classes = Application.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "front.url=https://root.dev.example.com",
        "app.alb.host=root-api.dev.example.com",
        "app.alb.subnets=127.0.0.1/32",
        "spring.datasource.url=jdbc:h2:mem:root_properties",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.enabled=false"
})
@ActiveProfiles("dev")
public class ApplicationPropertiesStartupTest {

    /** 管理画面の許可オリジン */
    private static final String FRONT = "https://root.dev.example.com";
    /** テスト用の ALB 専用ポート */
    @Value("${app.alb.port}")
    private int albPort;
    /** 登録状態と権限を返すテスト用の検索先 */
    @MockitoBean
    private RootUserQueryService rootUserQueryService;

    /**
     * ローカル環境の管理 API と競合しないポートを割り当てる。
     *
     * @param registry
     *     テスト用の設定登録先
     * @throws IOException
     *     空きポートが取得できない場合
     */
    @DynamicPropertySource
    static void configurePort(DynamicPropertyRegistry registry) throws IOException {
        try (var socket = new ServerSocket(0)) {
            int port = socket.getLocalPort();
            registry.add("app.alb.port", () -> port);
        }
    }

    /**
     * 両ポートの監視は転送情報を信用せず、内部ポートからは管理操作を受け付けない。
     *
     * @param port
     *     テスト専用サーバーのポート
     * @throws Exception
     *     セッション情報を取得できない場合
     */
    @Test
    void separatesHealthChecks(@LocalServerPort int port) throws Exception {
        try (var client = HttpClient.newHttpClient()) {
            for (int target : List.of(port, albPort)) {
                String base = "http://127.0.0.1:" + target;
                var health = HttpRequest.newBuilder(URI.create(base + "/actuator/health/liveness"))
                        .header("X-Forwarded-Proto", "https").build();
                var response = client.send(health, HttpResponse.BodyHandlers.ofString());
                assertThat(response.statusCode()).isEqualTo(200);
                assertThat(response.body()).isEqualTo("{\"status\":\"UP\"}");
                assertThat(response.headers().firstValue("Strict-Transport-Security")).isEmpty();
                var direct = HttpRequest.newBuilder(URI.create(base + "/api/root/session")).build();
                var rejected = client.send(direct, HttpResponse.BodyHandlers.discarding());
                assertThat(rejected.statusCode()).isEqualTo(target == port ? 403 : 400);
                assertThat(rejected.headers().firstValue("Set-Cookie").isPresent()).isFalse();
            }
        }
    }

    /**
     * 実際の Cookie でログインと再読込を行い、旧 CSRF とログアウト後の再利用を拒否する。
     *
     * @param encoder
     *     テスト用の照合値を作るエンコーダー
     * @throws Exception
     *     HTTP 要求またはセッション情報の取得に失敗した場合
     */
    @Test
    void protectsSessionCookie(@Autowired PasswordEncoder encoder) throws Exception {
        var user = new RootLoginInfo();
        user.setSeqRootLoginInfoId(42L);
        user.setPassword(encoder.encode("test-password"));
        user.setPasswordExpire(LocalDate.MAX);
        user.setDeleteFlag(false);
        when(rootUserQueryService.findById(42L)).thenReturn(Optional.of(user));
        when(rootUserQueryService.findWithRolesById(42L)).thenReturn(List.of(new CompositeRootUserInfo(
                42L, 1L, 2L, false, user.getPassword(), LocalDate.MAX, null, "01", "照会", null, null)));

        // 接続はループバックに固定し、Host だけ公開名のまま組み込み Tomcat に渡す。
        var proxy = ProxySelector.of(new InetSocketAddress("127.0.0.1", albPort));
        try (var client = HttpClient.newBuilder().proxy(proxy).build()) {
            var anonymous = client.send(forwarded("session").build(), HttpResponse.BodyHandlers.ofString());
            assertThat(anonymous.statusCode()).isEqualTo(200);
            assertThat(anonymous.headers().firstValue("Strict-Transport-Security")).contains("max-age=86400");
            assertThat(anonymous.headers().firstValue("Access-Control-Allow-Origin")).contains(FRONT);
            assertThat(anonymous.headers().firstValue("Access-Control-Allow-Credentials")).contains("true");
            String before = sessionCookie(anonymous);
            var mapper = new ObjectMapper();
            String token = mapper.readTree(anonymous.body()).get("csrf_token").asString();
            var login = forwarded("login").header("Cookie", before).header("X-CSRF-TOKEN", token)
                    .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString("""
                            {"seq_login_id":42,"password":"test-password"}
                            """)).build();
            var signedIn = client.send(login, HttpResponse.BodyHandlers.discarding());
            assertThat(signedIn.statusCode()).isEqualTo(200);
            String current = sessionCookie(signedIn);
            assertThat(current.equals(before)).isFalse();
            var reload = forwarded("session").header("Cookie", current).build();
            var session = mapper.readTree(client.send(reload, HttpResponse.BodyHandlers.ofString()).body());
            assertThat(session.get("seq_login_id").asString()).isEqualTo("42");
            var denied = forwarded("session").header("Cookie", current)
                    .setHeader("Origin", "https://other.dev.example.com").build();
            var rejected = client.send(denied, HttpResponse.BodyHandlers.discarding());
            assertThat(rejected.statusCode()).isEqualTo(403);
            assertThat(rejected.headers().firstValue("Access-Control-Allow-Origin")).isEmpty();
            var logout = forwarded("logout").header("Cookie", current).POST(HttpRequest.BodyPublishers.noBody());
            var stale = logout.setHeader("X-CSRF-TOKEN", token).build();
            assertThat(client.send(stale, HttpResponse.BodyHandlers.discarding()).statusCode()).isEqualTo(403);
            var valid = logout.setHeader("X-CSRF-TOKEN", session.get("csrf_token").asString()).build();
            var expired = client.send(valid, HttpResponse.BodyHandlers.discarding());
            assertThat(expired.statusCode()).isEqualTo(204);
            assertThat(sessionCookie(expired).equals("ROOTSESSION=")).isTrue();
            assertThat(expired.headers().firstValue("Set-Cookie").orElseThrow().contains("Max-Age=0")).isTrue();
            var reuse = forwarded("top").header("Cookie", current).build();
            assertThat(client.send(reuse, HttpResponse.BodyHandlers.discarding()).statusCode()).isEqualTo(401);
        }
    }

    /**
     * 管理画面用設定がdevの設定ファイルから反映され、利用先を初期化できることを確認する。
     *
     * @param controller
     *     管理画面用設定を利用するお知らせ一覧コントローラー
     * @param properties
     *     起動時にバインドされた管理画面用設定
     * @param environment
     *     起動時に読み込まれた設定の取得元
     */
    @Test
    void startsWithBoundFrontSettings(@Autowired NewsListApiController controller,
            @Autowired ApplicationProperties properties,
            @Autowired Environment environment) {
        assertThat(controller).isNotNull();
        assertThat(properties.frontUrl())
                .isEqualTo(environment.getRequiredProperty("front.url"));
        assertThat(properties.newsPage()).isEqualTo(
                environment.getRequiredProperty("front.news.page", Integer.class));
    }

    /**
     * ALB からの転送を模擬する。
     *
     * @param path
     *     管理 API の相対パス
     * @return 共通の転送情報を持つリクエストビルダー
     */
    private HttpRequest.Builder forwarded(String path) {
        return HttpRequest.newBuilder(URI.create("http://root-api.dev.example.com/api/root/" + path))
                .header("Origin", FRONT).header("X-Forwarded-Proto", "https")
                .header("X-Forwarded-Port", "443").header("X-Forwarded-For", "192.0.2.4");
    }

    /**
     * Cookie 値を診断に含めず、発行時と削除時の属性を確認する。
     *
     * @param response
     *     管理 API の応答
     * @return 次の要求に付ける Cookie
     */
    private String sessionCookie(HttpResponse<?> response) {
        String cookie = response.headers().firstValue("Set-Cookie").orElseThrow();
        assertThat(cookie.startsWith("ROOTSESSION=")).isTrue();
        for (String attribute : List.of("Path=/api/root", "HttpOnly", "SameSite=Lax", "Secure")) {
            assertThat(cookie.contains(attribute)).as(attribute).isTrue();
        }
        assertThat(cookie.contains("Domain=")).isFalse();
        return cookie.split(";", 2)[0];
    }
}
