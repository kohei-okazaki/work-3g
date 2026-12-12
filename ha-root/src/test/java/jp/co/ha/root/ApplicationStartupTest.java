package jp.co.ha.root;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import jp.co.ha.root.contents.top.controller.TopApiController;

/**
 * 管理者用APIの起動構成でコントローラーとその依存Beanの組み立てを検証する。
 *
 * @version 1.0.0
 */
@SpringBootTest(classes = Application.class, properties = {
        "spring.main.allow-circular-references=false",
        "spring.datasource.url=jdbc:h2:mem:root_startup",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.enabled=false"
})
@ActiveProfiles("local")
public class ApplicationStartupTest {

    /**
     * Webコンテキストの起動時にトップ情報コントローラーを生成できることを確認する。
     *
     * @param controller
     *     Springが組み立てたトップ情報コントローラー
     */
    @Test
    void startsWithController(@Autowired TopApiController controller) {
        assertNotNull(controller);
    }
}
