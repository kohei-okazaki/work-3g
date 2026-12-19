package jp.co.ha.dashboard.news.controller;

import static jp.co.ha.dashboard.view.DashboardView.NEWS_LIST;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import jp.co.ha.business.component.NewsComponent;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.system.SystemProperties;
import jp.co.ha.common.util.PagingViewFactory;
import jp.co.ha.common.web.controller.BaseWebController;
import jp.co.ha.dashboard.news.NewsArticleView;

/**
 * お知らせ情報画面コントローラ
 *
 * @version 1.0.0
 */
@Controller
@RequestMapping("news")
public class NewsController implements BaseWebController {

    /** ダッシュボードに表示するお知らせの一覧と総件数を取得するコンポーネント */
    private final NewsComponent component;
    /** システム設定ファイル情報 */
    private final SystemProperties systemConfig;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param component
     *     ダッシュボードに表示するお知らせの一覧と総件数を取得するコンポーネント
     * @param systemConfig
     *     システム設定ファイル情報
     */
    NewsController(NewsComponent component, SystemProperties systemConfig) {
        this.component = component;
        this.systemConfig = systemConfig;
    }

    /**
     * お知らせ一覧
     *
     * @param model
     *     画面の表示に必要な属性を設定するモデル
     * @param page
     *     ページ数
     * @return お知らせ一覧画面
     * @throws BaseException
     *     JSONファイルの読込に失敗した場合
     */
    @GetMapping("/list")
    public String list(Model model,
            @RequestParam(name = "page", defaultValue = "0", required = false) String page)
            throws BaseException {

        // ページング情報を取得(1ページあたりの表示件数は設定ファイルより取得)
        Pageable pageable = PagingViewFactory.getPageable(page, systemConfig.paging());

        model.addAttribute("newsList", component.getNewsList(pageable).stream()
                .map(NewsArticleView::from).toList());
        // ページング情報を設定
        model.addAttribute("paging", PagingViewFactory.getPageView(pageable,
                "/news/list?page", component.count()));

        return getView(model, NEWS_LIST);
    }

}
