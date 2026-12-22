package jp.co.ha.root.config;

import static org.assertj.core.api.Assertions.*;

import java.util.Map;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.validation.BindValidationException;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.PropertiesPropertySource;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.core.io.ClassPathResource;

/**
 * 管理画面用の既存の YAML キーと環境変数が設定 Bean に反映されることを検証する。
 *
 * @version 1.0.0
 */
public class ApplicationPropertiesTest {

    /**
     * 各プロファイルのURLと全画面のページ件数を設定クラスから取得できることを確認する。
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
            ApplicationProperties properties = context
                    .getBean(ApplicationProperties.class);
            assertThat(properties.frontUrl()).isEqualTo(yaml.getProperty("front.url"));
            assertThat(properties.newsPage()).isEqualTo(page(yaml, "news"));
            assertThat(properties.notePage()).isEqualTo(page(yaml, "note"));
            assertThat(properties.dashboardUserPage()).isEqualTo(page(yaml, "account"));
            assertThat(properties.apiPage()).isEqualTo(page(yaml, "api"));
            assertThat(properties.healthinfoPage()).isEqualTo(page(yaml, "healthinfo"));
            assertThat(properties.inquiryPage()).isEqualTo(page(yaml, "inquiry"));
            assertThat(properties.jobPage()).isEqualTo(page(yaml, "job"));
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
                    ApplicationProperties properties = context
                            .getBean(ApplicationProperties.class);
                    assertThat(properties.frontUrl())
                            .isEqualTo("https://dashboard.example.test");
                    assertThat(properties.newsPage()).isEqualTo(Integer.MIN_VALUE);
                    assertThat(properties.notePage()).isZero();
                    assertThat(properties.jobPage()).isEqualTo(Integer.MAX_VALUE);
                });
    }

    /**
     * 必須のURLやページ件数を省略した場合に起動が失敗することを確認する。
     *
     * @param key
     *     YAMLから取り除く設定キー
     */
    @ParameterizedTest
    @ValueSource(strings = { "front.url", "front.news.page" })
    void rejectsMissingRequiredSettings(String key) {
        Properties yaml = loadProfileProperties("local");
        yaml.remove(key);

        contextRunner(yaml, Map.of()).run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure())
                    .hasRootCauseInstanceOf(BindValidationException.class);
        });
    }

    /**
     * 環境変数で整数範囲外のページ件数を指定した場合に起動が失敗することを確認する。
     */
    @Test
    void rejectsInvalidPageSize() {
        contextRunner(loadProfileProperties("local"),
                Map.of("FRONT_NEWS_PAGE", "2147483648")).run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasStackTraceContaining("front.news.page");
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
    private ApplicationContextRunner contextRunner(Properties yaml,
            Map<String, Object> environment) {
        return new ApplicationContextRunner()
                .withUserConfiguration(FrontBinding.class)
                .withInitializer(context -> {
                    var propertySources = context.getEnvironment().getPropertySources();
                    propertySources.replace("systemEnvironment",
                            new SystemEnvironmentPropertySource("systemEnvironment",
                                    environment));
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

    /**
     * Webコンテキストを作らず、管理画面用の設定クラスをバインドする。
     *
     * @version 1.0.0
     */
    @EnableConfigurationProperties(ApplicationProperties.class)
    public static class FrontBinding {
    }
}
