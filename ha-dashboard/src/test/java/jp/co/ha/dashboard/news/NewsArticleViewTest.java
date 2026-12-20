package jp.co.ha.dashboard.news;

import static org.junit.jupiter.api.Assertions.*;

import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;

import jp.co.ha.business.news.dto.NewsDto;

/**
 * 保存済みのお知らせから許可した書式と絶対HTTPSリンクだけが残ることを検証する。
 *
 * @version 1.0.0
 */
public class NewsArticleViewTest {

    /** 許可タグとリンクは保持し、他の要素・属性や不適切なURLは除去する。 */
    @Test
    void preservesOnlyApprovedMarkup() {
        var article = new NewsDto();
        String formatted = "<p><strong>A</strong><br><b>B</b><em>C</em><i>D</i></p>"
                + "<ul><li>E</li></ul><ol><li>F</li></ol>";
        article.setDetail(formatted + "<section><a class='note' href='https://example.test/info'>記事</a>"
                + "<a href='/info'>相対</a><a href='http://example.test'>HTTP</a>"
                + "<a href='https:info'>ホストなし</a><a href='https://bad host/'>無効</a></section>");
        var view = NewsArticleView.from(article);
        assertTrue(view.safeDetail().startsWith(formatted));
        var body = Jsoup.parseBodyFragment(view.safeDetail()).body();
        assertEquals(0, body.select("section, [class]").size());
        assertEquals(1, body.select("a[href]").size());
        assertEquals("https://example.test/info", body.select("a[href]").attr("href"));
        assertEquals(5, body.select("a").size());
    }

    /** 直接生成した表示データでも本文にAlpine.jsの指示や任意の属性を残さない。 */
    @Test
    void sanitizesDetailAtConstruction() {
        var view = new NewsArticleView(1L, null, "見出し", null, null,
                "<p x-data='newsItem'><strong class='note'>案内</strong></p>");
        assertEquals("<p><strong>案内</strong></p>", view.safeDetail());
    }

    /** 本文未設定の既存データは空欄にする。 */
    @Test
    void rendersMissingDetailAsEmpty() {
        assertEquals("", NewsArticleView.from(new NewsDto()).safeDetail());
    }
}
