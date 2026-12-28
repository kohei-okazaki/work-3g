package jp.co.ha.root.config;

import jakarta.validation.constraints.NotNull;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.Name;
import org.springframework.validation.annotation.Validated;

/**
 * 管理画面の許可オリジンと一覧画面ごとのページ件数を保持する。
 *
 * @param frontUrl
 *     CORSで許可する管理画面のURL
 * @param newsPage
 *     お知らせ一覧の1ページあたりの件数
 * @param notePage
 *     メモ一覧の1ページあたりの件数
 * @param dashboardUserPage
 *     アプリ利用者一覧の1ページあたりの件数
 * @param apiPage
 *     APIログ一覧の1ページあたりの件数
 * @param healthinfoPage
 *     健康情報一覧の1ページあたりの件数
 * @param inquiryPage
 *     問い合わせ一覧の1ページあたりの件数
 * @param jobPage
 *     バッチ実行履歴一覧の1ページあたりの件数
 * @version 1.0.0
 */
@ConfigurationProperties("front")
@Validated
public record ApplicationProperties(
        @Name("url") @NotNull String frontUrl,
        @Name("news.page") @NotNull Integer newsPage,
        @Name("note.page") @NotNull Integer notePage,
        @Name("account.page") @NotNull Integer dashboardUserPage,
        @Name("api.page") @NotNull Integer apiPage,
        @Name("healthinfo.page") @NotNull Integer healthinfoPage,
        @Name("inquiry.page") @NotNull Integer inquiryPage,
        @Name("job.page") @NotNull Integer jobPage) {
}
