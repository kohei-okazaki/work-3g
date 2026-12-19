package jp.co.ha.dashboard.config;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/**
 * 画面移行後も全テンプレートがダッシュボードのCSPと出力規約を満たすことを確認する。
 *
 * @version 1.0.0
 */
public class DashboardTemplatePolicyTest {

    /**
     * 実行コードとスタイルの埋め込み、外部資材、生の本文の再導入を検知する。
     *
     * @throws IOException
     *     テンプレートを読み取れない場合
     */
    @Test
    void verifiesBrowserTemplates() throws IOException {
        var templates = new PathMatchingResourcePatternResolver().getResources("classpath:/templates/**/*.html");
        assertTrue(templates.length > 0);
        for (var resource : templates) {
            String location = resource.getURL().getPath();
            var html = Jsoup.parse(resource.getContentAsString(StandardCharsets.UTF_8));
            for (var script : html.select("script")) {
                assertTrue(script.attr("th:src").startsWith("@{/static/assets/"), location);
                assertTrue(script.data().isBlank(), location);
            }
            for (var link : html.select("link[rel=stylesheet]")) {
                assertTrue(link.attr("th:href").startsWith("@{/static/assets/"), location);
            }
            assertTrue(html.select("style, [style]").isEmpty(), location);
            assertTrue(html.select("[data-bs-toggle], [data-toggle], .btn, .form-control, .modal-body, "
                    + ".row, .mobile-menu-hidden, [th:href*=bootstrap], [th:src*=bootstrap]").isEmpty(), location);
            if (html.selectFirst("title") != null && !location.contains("/layout/")) {
                assertTrue(html.select("html").attr("th:replace").startsWith("~{layout/ui/page ::"), location);
            }
            for (var element : html.getAllElements()) {
                for (var attribute : element.attributes()) {
                    String key = attribute.getKey();
                    assertFalse(key.startsWith("on") || key.startsWith("th:on"), location);
                    if (key.equals("th:utext")) {
                        assertTrue(location.contains("news/list.html"), location);
                        assertEquals("${news.safeDetail}", attribute.getValue());
                    }
                }
            }
        }
    }
}
