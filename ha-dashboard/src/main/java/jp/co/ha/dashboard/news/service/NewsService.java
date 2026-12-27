package jp.co.ha.dashboard.news.service;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.ui.Model;

import jp.co.ha.business.news.service.NewsPublicationService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.PagingViewFactory;
import jp.co.ha.dashboard.news.NewsArticleView;

/**
 * お知らせの表示とページ情報の変換。
 *
 * @version 1.0.0
 */
@Service
public class NewsService {

    /** 公開済みのお知らせ */
    private final NewsPublicationService newsPublicationService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param newsPublicationService
     *     公開済みのお知らせ
     */
    NewsService(NewsPublicationService newsPublicationService) {
        this.newsPublicationService = newsPublicationService;
    }

    /**
     * 表示用の記事とページ情報を設定する。
     *
     * @param model
     *     表示先
     * @param pageable
     *     ページ条件
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    public void populate(Model model, Pageable pageable) throws BaseException {
        model.addAttribute("newsList", newsPublicationService.getNewsList(pageable).stream()
                .map(NewsArticleView::from).toList());
        // ページング情報を設定
        model.addAttribute("paging", PagingViewFactory.getPageView(pageable,
                "/news/list?page", newsPublicationService.count()));

    }
}
