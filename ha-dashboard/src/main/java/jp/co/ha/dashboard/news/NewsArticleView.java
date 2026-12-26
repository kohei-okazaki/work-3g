package jp.co.ha.dashboard.news;

import java.net.URI;
import java.net.URISyntaxException;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jsoup.safety.Cleaner;
import org.jsoup.safety.Safelist;

import jp.co.ha.business.news.dto.NewsDto;

/**
 * お知らせの書式とリンクを表示時の許可リストに制限する。
 *
 * @param seqNewsInfoId
 *     お知らせの識別子
 * @param date
 *     掲載日
 * @param title
 *     見出し
 * @param tagName
 *     タグの表示名
 * @param tagColor
 *     タグの色
 * @param safeDetail
 *     本文領域に出力できるHTML
 * @version 1.0.0
 */
public record NewsArticleView(Long seqNewsInfoId, String date, String title,
        String tagName, String tagColor, String safeDetail) {

    /** お知らせ本文で保持する書式とリンク属性 */
    private static final Cleaner cleaner = new Cleaner(Safelist.none()
            .addTags("p", "br", "strong", "b", "em", "i", "ul", "ol", "li", "a")
            .addAttributes("a", "href").addProtocols("a", "href", "https"));

    /**
     * 生成経路にかかわらず、非エスケープ出力に渡す本文を許可書式に限定する。
     *
     * @param seqNewsInfoId
     *     お知らせの識別子
     * @param date
     *     掲載日
     * @param title
     *     見出し
     * @param tagName
     *     タグの表示名
     * @param tagColor
     *     タグの色
     * @param safeDetail
     *     本文領域に出力できるHTML
     */
    public NewsArticleView {
        var document = cleaner
                .clean(Jsoup.parseBodyFragment(safeDetail == null ? "" : safeDetail));
        for (Element link : document.select("a[href]")) {
            if (!isHttpsUrl(link.attr("href"))) {
                link.removeAttr("href");
            }
        }
        document.outputSettings().prettyPrint(false);
        safeDetail = document.body().html();
    }

    /**
     * 保存済みの本文を変更せず、表示用データに変換する。
     *
     * @param article
     *     公開対象のお知らせ
     * @return ダッシュボードの表示用データ
     */
    public static NewsArticleView from(NewsDto article) {
        var tag = article.getTag();
        return new NewsArticleView(article.getSeqNewsInfoId(), article.getDate(),
                article.getTitle(),
                tag == null ? null : tag.getName(), tag == null ? null : tag.getColor(),
                article.getDetail());
    }

    /**
     * リンク先がホストを持つ絶対HTTPS URLか判定する。
     *
     * @param href
     *     許可リストで抽出したリンク先
     * @return 表示可能なURLの場合はtrue
     */
    private static boolean isHttpsUrl(String href) {
        try {
            URI url = new URI(href);
            return "https".equalsIgnoreCase(url.getScheme()) && url.getHost() != null;
        } catch (@SuppressWarnings("unused") URISyntaxException e) {
            return false;
        }
    }
}
