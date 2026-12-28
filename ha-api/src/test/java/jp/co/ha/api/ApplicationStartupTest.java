package jp.co.ha.api;

import static org.assertj.core.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import jp.co.ha.api.healthinfo.controller.HealthInfoRegistApiController;
import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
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

    /** 実際に外部送信せず、エラー通知の内容を確認する。 */
    @MockitoBean
    private SlackApiComponent slack;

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

    /**
     * 全機能のコントローラで不正なキーを応答・ログに残さず、健康情報のエラーだけを通知する。
     *
     * @param context
     *     APIのWebコンテキスト
     * @param output
     *     インターセプターと例外処理の出力
     * @throws Exception
     *     MVCリクエストの実行または応答の検証に失敗した場合
     */
    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void hidesRejectedApiKey(@Autowired WebApplicationContext context, CapturedOutput output) throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).build();
        String rejectedKey = "invalid-key-for-log-test";
        try {
            mvc.perform(get("/api/4/exercises").header("Api-Key", rejectedKey))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().json("""
                            {"result":"1","error":{"code":"CW0017","detail":"利用権限または運動の入力内容を確認してください。"}}
                            """, JsonCompareMode.STRICT));
            for (var path : List.of("/api/4/foods", "/api/4/meals", "/api/4/nutrition/goals")) {
                mvc.perform(get(path).header("Api-Key", rejectedKey))
                        .andExpect(status().isBadRequest())
                        .andExpect(content().json("""
                                {"result":"1","error":{"code":"CW0017","detail":"利用権限または入力内容を確認してください。"}}
                                """, JsonCompareMode.STRICT));
            }
            verifyNoInteractions(slack);

            for (var request : List.of(get("/api/4/healthinfo/17"),
                    post("/api/4/healthinfo").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"height\":170,\"weight\":60}"))) {
                mvc.perform(request.header("Api-Key", rejectedKey))
                        .andExpect(status().isBadRequest())
                        .andExpect(content().json("""
                                {"result":"1","error":{"code":"CW0017","detail":"apiKeyが64byteではありません"}}
                                """, JsonCompareMode.STRICT));
            }
            verify(slack, times(2)).send(ContentType.API, "(CW0017)apiKeyが64byteではありません");
            assertThat(output.getAll()).contains("#exercises", "#search", "#listMeals", "#goals", "#doGet", "#doPost")
                    .doesNotContain(rejectedKey);
        } finally {
            MDC.remove("id");
        }
    }
}
