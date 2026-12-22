package jp.co.ha.business.config;

import static org.assertj.core.api.Assertions.*;

import java.io.IOException;
import java.util.Objects;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.validation.BindValidationException;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.PropertiesPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;

import jp.co.ha.business.io.file.properties.HealthInfoProperties;
import jp.co.ha.common.aws.AwsProperties;
import software.amazon.awssdk.regions.Region;

/**
 * 外部設定のバインドが既存のキーと業務向け設定 Bean の値を引き継ぐことを確認する。
 *
 * @version 1.0.0
 */
public class BusinessPropertyConfigTest {

    /**
     * local と dev の設定から、環境変数で指定した内部APIの接続先を読み込む。
     *
     * @param profile
     *     読み込む設定ファイルの環境名
     * @param defaultQueueName
     *     環境変数で上書きしない場合のAPIログキュー名
     * @throws IOException
     *     環境別設定ファイルを読み込めない場合
     */
    @ParameterizedTest
    @CsvSource({ "local,local_api_log.fifo", "dev,dev_api_log.fifo" })
    void bindsExistingProfileSettings(String profile, String defaultQueueName)
            throws IOException {
        withSettings(loadSettings(profile))
                .withPropertyValues(
                        "HEALTHINFO_API_URL=http://ha-api:8081/api/",
                        "ROOT_API_URL=http://ha-root-api:8082/api/root/",
                        "HEALTHINFO_TRACK_API_URL=http://ha-track:8086/api/")
                .run(context -> {
                    assertThat(context)
                            .hasSingleBean(HealthInfoProperties.class)
                            .hasSingleBean(AwsProperties.class);
                    var environment = context.getEnvironment();
                    var healthInfo = context.getBean(HealthInfoProperties.class);
                    assertThat(healthInfo).isEqualTo(new HealthInfoProperties(
                            environment.getRequiredProperty("reference.file.path"),
                            environment.getRequiredProperty("healthinfo.node.api.url"),
                            environment.getRequiredProperty("healthinfo.dashboard.url"),
                            "http://ha-api:8081/api/",
                            "http://ha-root-api:8082/api/root/",
                            "http://ha-track:8086/api/",
                            environment.getRequiredProperty(
                                    "healthinfo.track.api.db.migrate.flg",
                                    Boolean.class)));

                    assertThat(context.getBean(AwsProperties.class))
                            .isEqualTo(new AwsProperties(
                                    Region.of(environment
                                            .getRequiredProperty("aws.region")),
                                    environment.getRequiredProperty("aws.s3.backet"),
                                    environment.getRequiredProperty(
                                            "aws.s3.connection.timeout", Integer.class),
                                    environment.getRequiredProperty(
                                            "aws.s3.socket.timeout", Integer.class),
                                    environment.getRequiredProperty(
                                            "aws.ses.connection.timeout", Integer.class),
                                    environment.getRequiredProperty(
                                            "aws.ses.socket.timeout", Integer.class),
                                    environment.getRequiredProperty("aws.ses.stubflag",
                                            Boolean.class),
                                    defaultQueueName,
                                    environment.getRequiredProperty(
                                            "aws.sqs.connection.timeout", Integer.class),
                                    environment.getRequiredProperty(
                                            "aws.sqs.socket.timeout", Integer.class),
                                    environment.getRequiredProperty(
                                            "aws.ssm.connection.timeout", Integer.class),
                                    environment.getRequiredProperty(
                                            "aws.ssm.socket.timeout", Integer.class)));
                });
    }

    /**
     * dev の内部APIの接続先には固定の既定値を持たせない。
     *
     * @throws IOException
     *     環境別設定ファイルを読み込めない場合
     */
    @Test
    void devUsesInternalApiEnvironmentVariablesWithoutDefaults() throws IOException {
        assertThat(loadSettings("dev"))
                .containsEntry("healthinfo.dashboard.url", "${HEALTHINFO_DASHBOARD_URL:}")
                .containsEntry("healthinfo.api.url", "${HEALTHINFO_API_URL}")
                .containsEntry("root.api.url", "${ROOT_API_URL}")
                .containsEntry("healthinfo.track.api.url", "${HEALTHINFO_TRACK_API_URL}");
    }

    /**
     * local では環境変数を指定しなければホスト上の各APIに接続する。
     *
     * @throws IOException
     *     環境別設定ファイルを読み込めない場合
     */
    @Test
    void localDefaultsToLocalhost() throws IOException {
        withSettings(loadSettings("local")).run(context -> {
            var healthInfo = context.getBean(HealthInfoProperties.class);
            assertThat(healthInfo.healthInfoDashboardUrl()).isEqualTo("http://localhost:8080/");
            assertThat(healthInfo.healthInfoApiUrl()).isEqualTo("http://localhost:8081/api/");
            assertThat(healthInfo.rootApiUrl()).isEqualTo("http://localhost:8082/api/root/");
            assertThat(healthInfo.trackApiUrl()).isEqualTo("http://localhost:8086/api/");
        });
    }

    /**
     * 必須設定を省略した場合にコンテキストの起動に失敗することを確認する。
     *
     * @param key
     *     設定ファイルから除く必須キー
     * @throws IOException
     *     環境別設定ファイルを読み込めない場合
     */
    @ParameterizedTest
    @ValueSource(strings = { "reference.file.path", "root.api.url",
            "healthinfo.track.api.db.migrate.flg",
            "aws.region", "aws.s3.backet", "aws.s3.connection.timeout",
            "aws.ses.stubflag", "aws.sqs.queue.api_log" })
    void rejectsMissingRequiredSettings(String key) throws IOException {
        Properties settings = loadSettings("dev");
        settings.remove(key);

        withSettings(settings).run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure())
                    .hasRootCauseInstanceOf(BindValidationException.class);
        });
    }

    /**
     * リージョン識別子や数値、真偽値の変換と、指定値による上書きを確認する。
     *
     * @param profile
     *     上書きの対象となる設定ファイルの環境名
     * @throws IOException
     *     環境別設定ファイルを読み込めない場合
     */
    @ParameterizedTest
    @ValueSource(strings = { "local", "dev" })
    void bindsExplicitOverrides(String profile) throws IOException {
        withSettings(loadSettings(profile))
                .withPropertyValues("HEALTHINFO_DASHBOARD_URL=https://dashboard.dev.example.test/",
                        "aws.region=us-east-42",
                        "aws.s3.connection.timeout=0",
                        "aws.ses.stubflag=false",
                        "healthinfo.track.api.db.migrate.flg=false")
                .run(context -> {
                    var aws = context.getBean(AwsProperties.class);
                    assertThat(context.getBean(HealthInfoProperties.class).healthInfoDashboardUrl())
                            .isEqualTo("https://dashboard.dev.example.test/");
                    assertThat(aws.region().id()).isEqualTo("us-east-42");
                    assertThat(aws.s3ConnnectionTimeout()).isZero();
                    assertThat(aws.sesStubFlag()).isFalse();
                    assertThat(context.getBean(HealthInfoProperties.class)
                            .trackApiDbMigrateFlg()).isFalse();
                });
    }

    /**
     * 数値または真偽値に変換できない設定を指定した場合に起動が失敗することを確認する。
     *
     * @param key
     *     上書きする設定キー
     * @param value
     *     変換できない設定値
     * @throws IOException
     *     環境別設定ファイルを読み込めない場合
     */
    @ParameterizedTest
    @CsvSource({ "aws.s3.connection.timeout,invalid",
            "healthinfo.track.api.db.migrate.flg,invalid" })
    void rejectsInvalidSettings(String key, String value) throws IOException {
        withSettings(loadSettings("dev"))
                .withPropertyValues(key + "=" + value)
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).hasStackTraceContaining(key);
                });
    }

    /**
     * 共通YAMLと環境別の外部設定を、必須項目の除外や上書きができる形で読み込む。
     *
     * @param profile
     *     設定ファイルの環境名
     * @return 共通設定と環境別設定のプロパティ
     * @throws IOException
     *     環境別設定ファイルを読み込めない場合
     */
    private Properties loadSettings(String profile) throws IOException {
        Properties settings = PropertiesLoaderUtils.loadProperties(
                new ClassPathResource(profile + "/healthInfo.properties"));
        var yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("common.yml"),
                new ClassPathResource("common-" + profile + ".yml"));
        settings.putAll(Objects.requireNonNull(yaml.getObject()));
        return settings;
    }

    /**
     * 環境別設定とテストで明示した上書きだけを参照するコンテキストを用意する。
     *
     * @param settings
     *     環境別設定
     * @return 業務設定を検証するコンテキストランナー
     */
    private ApplicationContextRunner withSettings(Properties settings) {
        return new ApplicationContextRunner()
                .withUserConfiguration(PropertyBinding.class)
                .withInitializer(context -> {
                    var sources = context.getEnvironment().getPropertySources();
                    sources.remove(
                            StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
                    sources.remove(
                            StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);
                    sources.addLast(
                            new PropertiesPropertySource("business-profile", settings));
                });
    }

    /**
     * 他の業務Beanを初期化せず、設定クラスの直接バインドを検証する。
     *
     * @version 1.0.0
     */
    @TestConfiguration(proxyBeanMethods = false)
    @EnableConfigurationProperties({ HealthInfoProperties.class, AwsProperties.class })
    public static class PropertyBinding {
    }
}
