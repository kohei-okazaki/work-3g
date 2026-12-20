package jp.co.ha.business.io.file.json.conf;

import static org.assertj.core.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.ResultType;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * 業務用JSONマッパーがアプリAPIの結果型を公開済みコードに変換することを検証する。
 *
 * @version 1.0.0
 */
public class JsonConfigTest {

    /**
     * Spring BootのJackson設定が反映され、アプリAPIの結果型も公開済みの数値文字列で出力されることを検証する。
     */
    @Test
    void serializesStandaloneResultCodesWithBootConfiguredMapper() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(JacksonAutoConfiguration.class))
                .withUserConfiguration(JsonConfig.class)
                .withPropertyValues("spring.jackson.serialization.indent-output=true")
                .run(context -> {
                    assertThat(context).hasSingleBean(JsonMapper.class);
                    var json = context.getBean(JsonMapper.class);
                    assertThat(json.isEnabled(SerializationFeature.INDENT_OUTPUT))
                            .isTrue();
                    assertEquals("\"0\"", json.writeValueAsString(ResultType.SUCCESS));
                    assertEquals("\"1\"", json.writeValueAsString(ResultType.FAILURE));
                });
    }
}
