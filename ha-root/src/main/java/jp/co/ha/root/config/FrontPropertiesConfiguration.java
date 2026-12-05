package jp.co.ha.root.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.annotation.Validated;

/**
 * 設定ファイルの front 配下を読み込み、既存の管理画面用設定 Bean に組み立てる。
 *
 * @version 1.0.0
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(FrontPropertiesConfiguration.FrontProperties.class)
public class FrontPropertiesConfiguration {

    /**
     * 画面ごとのページ件数を、コントローラーから従来のアクセサーで利用できる形にまとめる。
     *
     * @param front
     *     管理画面の URL とページ件数
     * @return 管理画面用設定
     */
    @Bean
    ApplicationProperties applicationProperties(FrontProperties front) {
        ApplicationProperties properties = new ApplicationProperties();
        properties.setFrontUrl(front.url());
        properties.setNewsPage(front.news().page());
        properties.setNotePage(front.note().page());
        properties.setAccountPage(front.account().page());
        properties.setApiPage(front.api().page());
        properties.setHealthinfoPage(front.healthinfo().page());
        properties.setInquiryPage(front.inquiry().page());
        properties.setJobPage(front.job().page());
        return properties;
    }

    /**
     * 管理画面設定の既存の階層を表す。
     *
     * @param url
     *     CORS で許可する管理画面の URL
     * @param news
     *     お知らせ一覧の設定
     * @param note
     *     メモ一覧の設定
     * @param account
     *     アプリ利用者一覧の設定
     * @param api
     *     API ログ一覧の設定
     * @param healthinfo
     *     健康情報一覧の設定
     * @param inquiry
     *     問い合わせ一覧の設定
     * @param job
     *     バッチ実行履歴一覧の設定
     * @version 1.0.0
     */
    @ConfigurationProperties("front")
    @Validated
    record FrontProperties(
            @NotNull String url,
            @NotNull @Valid PageProperties news,
            @NotNull @Valid PageProperties note,
            @NotNull @Valid PageProperties account,
            @NotNull @Valid PageProperties api,
            @NotNull @Valid PageProperties healthinfo,
            @NotNull @Valid PageProperties inquiry,
            @NotNull @Valid PageProperties job) {
    }

    /**
     * 一覧画面のページ設定を表す。
     *
     * @param page
     *     1 ページあたりの件数。整数の指定が必要
     * @version 1.0.0
     */
    record PageProperties(@NotNull Integer page) {
    }
}
