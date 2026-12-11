package jp.co.ha.root.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;

import jp.co.ha.root.Application;
import jp.co.ha.root.contents.news.controller.NewsListApiController;

/**
 * 管理者APIの起動構成で管理画面用設定と利用先の一覧コントローラーが登録されることを検証する。
 *
 * @version 1.0.0
 */
@SpringBootTest(classes = Application.class, properties = {
        "spring.datasource.url=jdbc:h2:mem:root_properties",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.enabled=false",
        "logging.config=classpath:org/springframework/boot/logging/logback/defaults.xml"
})
@ActiveProfiles("dev")
public class ApplicationPropertiesStartupTest {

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
            @Autowired ApplicationProperties properties, @Autowired Environment environment) {
        assertThat(controller).isNotNull();
        assertThat(properties.frontUrl()).isEqualTo(environment.getRequiredProperty("front.url"));
        assertThat(properties.newsPage()).isEqualTo(environment.getRequiredProperty("front.news.page", Integer.class));
    }
}
