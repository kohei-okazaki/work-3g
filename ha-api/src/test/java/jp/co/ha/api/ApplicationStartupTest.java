package jp.co.ha.api;

import static org.assertj.core.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import jp.co.ha.api.healthinfo.controller.HealthInfoRegistApiController;
import jp.co.ha.common.log.MDC;

/**
 * 健康管理APIの起動構成でコントローラーとその依存Beanの組み立てを検証する。
 *
 * @version 1.0.0
 */
@SpringBootTest(classes = Application.class, properties = {
        "spring.main.allow-circular-references=false",
        "spring.datasource.url=jdbc:h2:mem:api_startup",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.enabled=false"
})
@ActiveProfiles("local")
public class ApplicationStartupTest {

    /**
     * Webコンテキストの起動時に健康情報登録コントローラーを生成できることを確認する。
     *
     * @param controller
     *     Springが組み立てた健康情報登録コントローラー
     */
    @Test
    void startsWithController(@Autowired HealthInfoRegistApiController controller) {
        assertNotNull(controller);
    }

    /**
     * 実際のMVC設定でAPIキー不足の応答と標準ゲージを使った開始・終了ログを確認する。
     *
     * @param context
     *     APIのWebコンテキスト
     * @param output
     *     API呼び出し時のログ
     * @throws Exception
     *     MVCリクエストの実行に失敗した場合
     */
    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void logsJvmHeapForApiRequest(@Autowired WebApplicationContext context,
            CapturedOutput output) throws Exception {
        try {
            MockMvcBuilders.webAppContextSetup(context).build()
                    .perform(get("/api/4/healthinfo/17"))
                    .andExpect(status().isBadRequest());
            assertThat(output.getAll())
                    .containsPattern(
                            "START .*#doGet\\[URI=/api/\\{seq_user_id}/healthinfo/\\{seq_health_info_id},METHOD=GET],Memory=[0-9,]+KB")
                    .containsPattern("END .*#doGet,Memory=[0-9,]+KB");
        } finally {
            MDC.remove("id");
        }
    }
}
