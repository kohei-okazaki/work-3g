package jp.co.ha.dashboard;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import jp.co.ha.dashboard.login.controller.LoginController;

/**
 * ダッシュボードの起動構成でコントローラーとその依存Beanの組み立てを検証する。
 * スケジューラーを置き換え、起動確認中の回復メール処理を抑止する。
 *
 * @version 1.0.0
 */
@SpringBootTest(classes = Application.class, properties = {
        "spring.main.allow-circular-references=false",
        "spring.datasource.url=jdbc:h2:mem:dashboard_startup",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.enabled=false"
})
@ActiveProfiles("local")
@MockitoBean(types = TaskScheduler.class)
public class ApplicationStartupTest {

    /**
     * Webコンテキストの起動時にログインコントローラーを生成できることを確認する。
     *
     * @param controller
     *     Springが組み立てたログインコントローラー
     */
    @Test
    void startsWithController(@Autowired LoginController controller) {
        assertNotNull(controller);
    }
}
