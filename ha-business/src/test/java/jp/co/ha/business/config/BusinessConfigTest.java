package jp.co.ha.business.config;

import static org.assertj.core.api.Assertions.*;

import java.util.Arrays;
import java.util.Set;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.context.PropertyPlaceholderAutoConfiguration;
import org.springframework.boot.http.converter.autoconfigure.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.restclient.autoconfigure.RestClientAutoConfiguration;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.support.PropertySourcesPlaceholderConfigurer;
import org.springframework.core.env.StandardEnvironment;

import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.ResultType;
import jp.co.ha.business.io.file.json.conf.JsonConfig;
import jp.co.ha.business.io.file.properties.HealthInfoProperties;
import jp.co.ha.common.aws.AwsProperties;
import jp.co.ha.common.config.CommonConfig;
import jp.co.ha.common.io.file.json.reader.JsonReader;
import jp.co.ha.common.system.SystemProperties;
import jp.co.ha.common.web.api.BaseApi;
import tools.jackson.databind.json.JsonMapper;

/**
 * 共通・業務の設定を同じコンテキストで読み込み、外部設定の解決とBean登録を検証する。
 *
 * @version 1.0.0
 */
public class BusinessConfigTest {

    /**
     * 共通・業務設定が直接バインドされ、JSONリーダーと外部APIクライアントが自動構成を利用できることを確認する。
     *
     * @param profile
     *     設定ファイルを選ぶプロファイル名
     * @param queueName
     *     適用されるAPIログキュー名
     */
    @ParameterizedTest
    @CsvSource({ "local,local_api_log.fifo", "dev,dev_api_log.fifo" })
    void resolvesImportedPropertiesWithBootAutoConfiguration(String profile,
            String queueName) {
        String apiUrl = "http://ha-api.example.test/api/";
        new ApplicationContextRunner()
                .withConfiguration(
                        AutoConfigurations.of(PropertyPlaceholderAutoConfiguration.class,
                                JacksonAutoConfiguration.class,
                                HttpMessageConvertersAutoConfiguration.class,
                                RestClientAutoConfiguration.class))
                .withUserConfiguration(CommonConfig.class, BusinessConfig.class,
                        ImportedValues.class)
                .withPropertyValues("spring.profiles.active=" + profile,
                        "spring.config.import=classpath:/common.yml,classpath:/"
                                + profile + "/healthInfo.properties",
                        "HEALTHINFO_API_URL=" + apiUrl,
                        "API_LOG_QUEUE_NAME=dev_api_log.fifo")
                .withInitializer(context -> {
                    var sources = context.getEnvironment().getPropertySources();
                    sources.remove(
                            StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
                    sources.remove(
                            StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);
                })
                .withInitializer(new ConfigDataApplicationContextInitializer())
                // 設定の検証に必要なBeanのみ取得し、DBなどに依存する業務Beanの初期化を避ける。
                .withInitializer(context -> context.addBeanFactoryPostProcessor(
                        factory -> Arrays.stream(factory.getBeanDefinitionNames())
                                .map(factory::getBeanDefinition)
                                .forEach(definition -> definition.setLazyInit(true))))
                .run(context -> {
                    assertThat(context)
                            .hasSingleBean(PropertySourcesPlaceholderConfigurer.class)
                            .hasSingleBean(JsonConfig.class)
                            .hasSingleBean(JsonMapper.class)
                            .hasSingleBean(JsonReader.class)
                            .hasSingleBean(SystemProperties.class)
                            .hasSingleBean(AwsProperties.class)
                            .hasSingleBean(HealthInfoProperties.class);
                    assertThat(context.getBeansOfType(BaseApi.class).keySet()).isEqualTo(Set.of(
                            "healthInfoRegistApi", "healthInfoMigrateApi", "basicHealthInfoCalcApi",
                            "breathingCapacityCalcApi", "calorieCalcApi"));
                    assertThat(context.getBean(JsonReader.class).read(ResultType.FAILURE))
                            .isEqualTo("\"1\"");
                    assertThat(context.getBeanFactory()
                            .getBeanDefinition("propertySourcesPlaceholderConfigurer")
                            .getBeanClassName()).isEqualTo(
                                    PropertyPlaceholderAutoConfiguration.class.getName());
                    var values = context.getBean(ImportedValues.class);
                    assertThat(values.profile()).isEqualTo(profile);
                    assertThat(context.getBean(SystemProperties.class))
                            .isEqualTo(new SystemProperties("10",
                                    SystemProperties.Environment.of(profile)));
                    assertThat(values.apiUrl()).isNotBlank().isEqualTo(apiUrl)
                            .isEqualTo(context.getBean(HealthInfoProperties.class)
                                    .healthInfoApiUrl());
                    var aws = context.getBean(AwsProperties.class);
                    assertThat(aws.region().id()).isEqualTo("ap-northeast-1");
                    assertThat(aws.backet()).isEqualTo("healthinfo-app-" + profile);
                    assertThat(aws.apiLogQueueName()).isEqualTo(queueName);
                });
    }

    /**
     * インポートされた設定をValueアノテーションで受け取るテスト用のBean。
     *
     * @param profile
     *     共通設定に記載された環境名
     * @param apiUrl
     *     業務設定に記載された健康情報APIの接続先
     * @version 1.0.0
     */
    public record ImportedValues(@Value("${system.env}") String profile,
            @Value("${healthinfo.api.url}") String apiUrl) {
    }
}
