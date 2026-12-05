package jp.co.ha.business.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.Properties;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.bind.validation.BindValidationException;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.PropertiesPropertySource;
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
     * local と dev の設定から従来どおりの値を読み込み、接続先の上書きを反映する。
     *
     * @param profile
     *     読み込む設定ファイルの環境名
     * @throws IOException
     *     環境別設定ファイルを読み込めない場合
     */
    @ParameterizedTest
    @ValueSource(strings = { "local", "dev" })
    void bindsExistingProfileSettings(String profile) throws IOException {
        withSettings(loadSettings(profile))
                .withPropertyValues(
                        "HEALTHINFO_TRACK_API_URL=http://127.0.0.1:65534/track",
                        "API_LOG_QUEUE_NAME=queue-from-override")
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
                            environment.getRequiredProperty("healthinfo.api.url"),
                            environment.getRequiredProperty("root.api.url"),
                            "http://127.0.0.1:65534/track",
                            environment.getRequiredProperty(
                                    "healthinfo.track.api.db.migrate.flg", Boolean.class)));

                    assertThat(context.getBean(AwsProperties.class)).isEqualTo(new AwsProperties(
                            Region.of(environment.getRequiredProperty("aws.region")),
                            environment.getRequiredProperty("aws.s3.backet"),
                            environment.getRequiredProperty("aws.s3.connection.timeout", Integer.class),
                            environment.getRequiredProperty("aws.s3.socket.timeout", Integer.class),
                            environment.getRequiredProperty("aws.ses.connection.timeout", Integer.class),
                            environment.getRequiredProperty("aws.ses.socket.timeout", Integer.class),
                            environment.getRequiredProperty("aws.ses.stubflag", Boolean.class),
                            environment.getRequiredProperty("aws.sqs.queue.api_log"),
                            environment.getRequiredProperty("aws.sqs.connection.timeout", Integer.class),
                            environment.getRequiredProperty("aws.sqs.socket.timeout", Integer.class),
                            environment.getRequiredProperty("aws.ssm.connection.timeout", Integer.class),
                            environment.getRequiredProperty("aws.ssm.socket.timeout", Integer.class)));
                });
    }

    /**
     * 必須のフラグを省略した場合に既定値へ置き換えず、コンテキストの起動に失敗する。
     *
     * @param key
     *     設定ファイルから除く必須キー
     * @throws IOException
     *     環境別設定ファイルを読み込めない場合
     */
    @ParameterizedTest
    @ValueSource(strings = { "aws.ses.stubflag", "healthinfo.track.api.db.migrate.flg" })
    void rejectsMissingRequiredFlags(String key) throws IOException {
        Properties settings = loadSettings("dev");
        settings.remove(key);

        withSettings(settings).run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure())
                    .hasRootCauseInstanceOf(BindValidationException.class);
        });
    }

    /**
     * アプリケーションが利用する環境別の業務設定をテストの入力として読み込む。
     *
     * @param profile
     *     設定ファイルの環境名
     * @return 業務設定ファイルのプロパティ
     * @throws IOException
     *     環境別設定ファイルを読み込めない場合
     */
    private Properties loadSettings(String profile) throws IOException {
        Properties settings = PropertiesLoaderUtils.loadProperties(
                new ClassPathResource(profile + "/healthInfo.properties"));
        settings.putAll(PropertiesLoaderUtils.loadProperties(
                new ClassPathResource(profile + "/aws.properties")));
        return settings;
    }

    /**
     * 環境別設定を参照する業務設定用のコンテキストを用意する。
     *
     * @param settings
     *     環境別設定
     * @return 業務設定を検証するコンテキストランナー
     */
    private ApplicationContextRunner withSettings(Properties settings) {
        return new ApplicationContextRunner()
                .withUserConfiguration(BusinessPropertyConfig.class)
                .withInitializer(context -> context.getEnvironment().getPropertySources()
                        .addLast(new PropertiesPropertySource("business-profile", settings)));
    }
}
