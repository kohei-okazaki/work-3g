package jp.co.ha.root.config;

import static org.assertj.core.api.Assertions.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;

import jp.co.ha.root.Application;
import jp.co.ha.root.contents.news.controller.NewsListApiController;

/**
 * 管理者APIの起動構成で管理画面用設定と利用先の一覧コントローラーが登録されることを検証する。
 *
 * @version 1.0.0
 */
@SpringBootTest(classes = Application.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:root_properties",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.enabled=false"
})
@ActiveProfiles("dev")
public class ApplicationPropertiesStartupTest {

    /**
     * 組み込みサーバーが dev 用の Cookie 属性を実際に返すことを確認する。
     *
     * @param port
     *     テスト専用サーバーのポート
     * @throws Exception
     *     セッション情報を取得できない場合
     */
    @Test
    void protectsSessionCookie(@LocalServerPort int port) throws Exception {
        try (var client = HttpClient.newHttpClient()) {
            var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/root/session"))
                    .GET().build();
            var response = client.send(request, HttpResponse.BodyHandlers.discarding());
            assertThat(response.statusCode()).isEqualTo(200);
            String cookie = response.headers().firstValue("Set-Cookie").orElseThrow();
            assertThat(cookie.startsWith("ROOTSESSION=")).isTrue();
            for (String attribute : java.util.List.of("Path=/api/root", "HttpOnly", "SameSite=Lax", "Secure")) {
                assertThat(cookie.contains(attribute)).as(attribute).isTrue();
            }
            assertThat(cookie.contains("Domain=")).isFalse();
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
}
