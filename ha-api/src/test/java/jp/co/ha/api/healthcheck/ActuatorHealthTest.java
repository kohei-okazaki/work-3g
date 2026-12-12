package jp.co.ha.api.healthcheck;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.Filter;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.availability.AvailabilityChangeEvent;
import org.springframework.boot.availability.LivenessState;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.http.MediaType;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.config.BeanIds;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import jp.co.ha.api.config.ApiConfigTest.SecurityFixture;

/**
 * 健康管理APIの設定で自動構成されるヘルスチェックを検証する。
 *
 * @version 1.0.0
 */
public class ActuatorHealthTest {

    /**
     * APIキーなしで集約結果を取得でき、公開範囲がヘルスチェックに限られることを確認する。
     */
    @Test
    void exposesOnlyHealthWithoutAnApiKey() {
        contextRunner().run(context -> {
            AvailabilityChangeEvent.publish(context, LivenessState.CORRECT);
            AvailabilityChangeEvent.publish(context, ReadinessState.ACCEPTING_TRAFFIC);
            var mvc = MockMvcBuilders.webAppContextSetup(context)
                    .addFilters(context.getBean(BeanIds.SPRING_SECURITY_FILTER_CHAIN, Filter.class))
                    .build();

            mvc.perform(get("/actuator/health").accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.status").value("UP"))
                    .andExpect(jsonPath("$.components").doesNotExist())
                    .andExpect(jsonPath("$.details").doesNotExist());
            mvc.perform(get("/actuator/health/db")).andExpect(status().isNotFound());
            mvc.perform(get("/actuator/env")).andExpect(status().isNotFound());
            mvc.perform(get("/actuator")).andExpect(status().isNotFound());
        });
    }

    /**
     * 起動後にDB接続を失うと集約ヘルスチェックが障害を返し、livenessは成功することを確認する。
     */
    @Test
    void reportsDatabaseFailureWhileLivenessIsUp() {
        contextRunner().run(context -> {
            AvailabilityChangeEvent.publish(context, LivenessState.CORRECT);
            AvailabilityChangeEvent.publish(context, ReadinessState.ACCEPTING_TRAFFIC);
            context.getBean(DriverManagerDataSource.class)
                    .setUrl("jdbc:h2:mem:api_actuator_missing;IFEXISTS=TRUE");
            var mvc = MockMvcBuilders.webAppContextSetup(context)
                    .addFilters(context.getBean(BeanIds.SPRING_SECURITY_FILTER_CHAIN, Filter.class))
                    .build();

            mvc.perform(get("/actuator/health").accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.status").value("DOWN"))
                    .andExpect(jsonPath("$.components").doesNotExist())
                    .andExpect(jsonPath("$.details").doesNotExist());
            mvc.perform(get("/actuator/health/liveness").accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("UP"));
            mvc.perform(get("/api/healthcheck")).andExpect(status().isNotFound());
        });
    }

    /**
     * APIの設定ファイルを読み込み、テスト用DBに対して自動構成を実行する。
     *
     * @return ActuatorとAPIのテスト用Webコンテキストの起動設定
     */
    private WebApplicationContextRunner contextRunner() {
        return new WebApplicationContextRunner()
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withUserConfiguration(ActuatorFixture.class, SecurityFixture.class)
                .withPropertyValues("spring.flyway.enabled=false", "spring.sql.init.mode=never")
                .withBean(DriverManagerDataSource.class, () -> new DriverManagerDataSource("jdbc:h2:mem:api_actuator"));
    }

    /**
     * テスト用のWebコンテキストでSpring Bootの自動構成を有効にする。
     *
     * @version 1.0.0
     */
    @TestConfiguration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    public static class ActuatorFixture {
    }
}
