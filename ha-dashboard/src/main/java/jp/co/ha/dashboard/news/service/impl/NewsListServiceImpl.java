package jp.co.ha.dashboard.news.service.impl;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.ui.Model;

import jp.co.ha.business.news.service.NewsPublicationService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.PagingViewFactory;
import jp.co.ha.dashboard.news.NewsArticleView;
import jp.co.ha.dashboard.news.service.NewsListService;

/**
 * お知らせの表示とページ情報の変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class NewsListServiceImpl implements NewsListService {

    /** 公開済みのお知らせ */
    private final NewsPublicationService component;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param component
     *     公開済みのお知らせ
     */
    NewsListServiceImpl(NewsPublicationService component) {
        this.component = component;
    }

    @Override
    public void populate(Model model, Pageable pageable) throws BaseException {
        model.addAttribute("newsList", component.getNewsList(pageable).stream()
                .map(NewsArticleView::from).toList());
        // ページング情報を設定
        model.addAttribute("paging", PagingViewFactory.getPageView(pageable,
                "/news/list?page", component.count()));

    }
}
