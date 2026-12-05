package jp.co.ha.root.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.PropertiesPropertySource;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.core.io.ClassPathResource;

/**
 * 管理画面用の既存の YAML キーと環境変数が設定 Bean に反映されることを検証する。
 *
 * @version 1.0.0
 */
public class FrontPropertiesConfigurationTest {

    /**
     * 各プロファイルの URL と全画面のページ件数を既存のアクセサーから取得できることを確認する。
     *
     * @param profile
     *     設定を読み込むプロファイル
     */
    @ParameterizedTest
    @ValueSource(strings = { "local", "dev" })
    void bindsProfileProperties(String profile) {
        Properties yaml = loadProfileProperties(profile);

        contextRunner(yaml, Map.of()).run(context -> {
            assertThat(context).hasSingleBean(ApplicationProperties.class);
            ApplicationProperties properties = context.getBean("applicationProperties",
                    ApplicationProperties.class);
            assertThat(properties.getFrontUrl()).isEqualTo(yaml.getProperty("front.url"));
            assertThat(properties.getNewsPage()).isEqualTo(page(yaml, "news"));
            assertThat(properties.getNotePage()).isEqualTo(page(yaml, "note"));
            assertThat(properties.getAccountPage()).isEqualTo(page(yaml, "account"));
            assertThat(properties.getApiPage()).isEqualTo(page(yaml, "api"));
            assertThat(properties.getHealthinfoPage()).isEqualTo(page(yaml, "healthinfo"));
            assertThat(properties.getInquiryPage()).isEqualTo(page(yaml, "inquiry"));
            assertThat(properties.getJobPage()).isEqualTo(page(yaml, "job"));
        });
    }

    /**
     * 環境変数による上書きと、従来の整数として扱えるページ件数の範囲を確認する。
     */
    @Test
    void bindsEnvironmentOverrides() {
        contextRunner(loadProfileProperties("local"), Map.of(
                "FRONT_URL", "https://dashboard.example.test",
                "FRONT_NEWS_PAGE", Integer.toString(Integer.MIN_VALUE),
                "FRONT_NOTE_PAGE", "0",
                "FRONT_JOB_PAGE", Integer.toString(Integer.MAX_VALUE))).run(context -> {
                    assertThat(context).hasSingleBean(ApplicationProperties.class);
                    ApplicationProperties properties = context.getBean(ApplicationProperties.class);
                    assertThat(properties.getFrontUrl()).isEqualTo("https://dashboard.example.test");
                    assertThat(properties.getNewsPage()).isEqualTo(Integer.MIN_VALUE);
                    assertThat(properties.getNotePage()).isZero();
                    assertThat(properties.getJobPage()).isEqualTo(Integer.MAX_VALUE);
                });
    }

    /**
     * 必須のページ件数が設定されていない場合に起動が失敗することを確認する。
     */
    @Test
    void rejectsMissingRequiredPage() {
        Properties yaml = loadProfileProperties("local");
        yaml.remove("front.news.page");

        contextRunner(yaml, Map.of()).run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).hasStackTraceContaining("front")
                    .hasStackTraceContaining("news");
        });
    }

    /**
     * 外部サービスを初期化せず、実際の設定 Bean の生成と優先順位を検証するコンテキストを作る。
     *
     * @param yaml
     *     プロファイル別 YAML の設定値
     * @param environment
     *     YAML を上書きする環境変数
     * @return 管理画面設定のテスト用コンテキストランナー
     */
    private ApplicationContextRunner contextRunner(Properties yaml, Map<String, Object> environment) {
        return new ApplicationContextRunner()
                .withUserConfiguration(FrontPropertiesConfiguration.class)
                .withInitializer(context -> {
                    var propertySources = context.getEnvironment().getPropertySources();
                    propertySources.replace("systemEnvironment",
                            new SystemEnvironmentPropertySource("systemEnvironment", environment));
                    propertySources.addAfter("systemEnvironment",
                            new PropertiesPropertySource("frontProfile", yaml));
                });
    }

    /**
     * 管理画面設定を含むプロファイル別 YAML を読み込む。
     *
     * @param profile
     *     読み込むプロファイル
     * @return プロファイル別の設定値
     */
    private Properties loadProfileProperties(String profile) {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application-" + profile + ".yml"));
        return yaml.getObject();
    }

    /**
     * YAML で定義されたページ件数を検証用の整数に変換する。
     *
     * @param yaml
     *     プロファイル別 YAML の設定値
     * @param screen
     *     設定キーの画面名部分
     * @return YAML に指定されたページ件数
     */
    private int page(Properties yaml, String screen) {
        return Integer.parseInt(yaml.getProperty("front." + screen + ".page"));
    }
}
