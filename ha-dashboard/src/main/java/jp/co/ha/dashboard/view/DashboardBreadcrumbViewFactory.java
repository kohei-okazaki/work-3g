package jp.co.ha.dashboard.view;

import jp.co.ha.common.web.view.BreadcrumbView;
import jp.co.ha.common.web.view.BreadcrumbView.Breadcrumb;

/**
 * ダッシュボードのパンくず情報ViewのFactoryクラス
 *
 * @version 1.0.0
 */
public class DashboardBreadcrumbViewFactory {

    /**
     * 分析を起点にし、過去の結果からは履歴一覧にも戻れるようにする。
     *
     * @param title
     *     現在の下位画面名。分析画面ではnull
     * @return AI健康分析のパンくず
     */
    public static BreadcrumbView getAiHealth(String title) {
        var view = getTop(false);
        var analysis = new Breadcrumb();
        analysis.setViewName("AI健康分析");
        analysis.setUrl("/ai-health");
        analysis.setCurrent(title == null);
        view.addBreadcrumb(analysis);
        if ("分析結果の詳細".equals(title)) {
            var history = new Breadcrumb();
            history.setViewName("AI分析履歴");
            history.setUrl("/ai-health/history");
            history.setCurrent(false);
            view.addBreadcrumb(history);
        }
        if (title != null) {
            var current = new Breadcrumb();
            current.setViewName(title);
            current.setCurrent(true);
            view.addBreadcrumb(current);
        }
        return view;
    }

    /**
     * 運動の各画面から履歴へ戻れる階層を作る。
     *
     * @param title
     *     現在の画面名
     * @return 運動管理のパンくず
     */
    public static BreadcrumbView getWorkout(String title) {
        var view = getTop(false);
        var history = new Breadcrumb();
        history.setViewName("運動履歴");
        history.setUrl("/workouts");
        history.setCurrent("運動履歴".equals(title));
        view.addBreadcrumb(history);
        if (!"運動履歴".equals(title)) {
            var current = new Breadcrumb();
            current.setViewName(title);
            current.setCurrent(true);
            view.addBreadcrumb(current);
        }
        return view;
    }

    /**
     * プライベートコンストラクタ
     */
    private DashboardBreadcrumbViewFactory() {
    }

    /**
     * デフォルトのパンくずリスト情報Viewを返す
     *
     * @return パンくずリスト情報View
     */
    public static BreadcrumbView getDefault() {
        return new BreadcrumbView();
    }

    /**
     * TOP画面のパンくずリスト情報Viewを返す
     *
     * @param isCurrent
     *     現在地
     * @return パンくずリスト情報View
     */
    public static BreadcrumbView getTop(boolean isCurrent) {
        BreadcrumbView view = new BreadcrumbView();

        Breadcrumb top = new Breadcrumb();
        top.setViewName("TOP");
        top.setUrl("/top");
        top.setCurrent(isCurrent);
        view.addBreadcrumb(top);

        return view;
    }

    /**
     * 健康情報画面のパンくずリスト情報Viewを返す
     *
     * @return パンくずリスト情報View
     */
    public static BreadcrumbView getHealthInfo() {
        BreadcrumbView view = getTop(false);

        Breadcrumb healthInfo = new Breadcrumb();
        healthInfo.setViewName("健康情報登録");
        healthInfo.setUrl("/healthinfo/input");
        healthInfo.setCurrent(true);
        view.addBreadcrumb(healthInfo);

        return view;
    }

    /**
     * 健康情報照会画面のパンくずリスト情報Viewを返す
     *
     * @return パンくずリスト情報View
     */
    public static BreadcrumbView getHealthInfoReference() {
        return getHealthInfoReference(true);
    }

    /**
     * 健康情報照会画面のパンくずリスト情報Viewを返す
     *
     * @param isCurrent
     *     現在地
     * @return パンくずリスト情報View
     */
    public static BreadcrumbView getHealthInfoReference(boolean isCurrent) {
        BreadcrumbView view = getTop(false);

        Breadcrumb healthInfoRef = new Breadcrumb();
        healthInfoRef.setViewName("健康情報照会");
        healthInfoRef.setUrl("/healthinforeference/index");
        healthInfoRef.setCurrent(isCurrent);
        view.addBreadcrumb(healthInfoRef);

        return view;
    }

    /**
     * 健康情報詳細画面のパンくずリスト情報Viewを返す
     *
     * @return パンくずリスト情報View
     */
    public static BreadcrumbView getHealthInfoDetail() {
        BreadcrumbView view = getHealthInfoReference(false);

        Breadcrumb healthInfoRef = new Breadcrumb();
        healthInfoRef.setViewName("健康情報詳細");
        healthInfoRef.setUrl("/healthinforeference/detail");
        healthInfoRef.setCurrent(true);
        view.addBreadcrumb(healthInfoRef);

        return view;
    }

    /**
     * ユーザ設定画面のパンくずリスト情報Viewを返す
     *
     * @return パンくずリスト情報View
     */
    public static BreadcrumbView getDashboardUserSetting() {
        BreadcrumbView view = getTop(false);

        Breadcrumb dashboardUserSetting = new Breadcrumb();
        dashboardUserSetting.setViewName("ユーザ設定");
        dashboardUserSetting.setUrl("/accountsetting/input");
        dashboardUserSetting.setCurrent(true);
        view.addBreadcrumb(dashboardUserSetting);

        return view;
    }

    /**
     * ユーザ作成画面のパンくずリスト情報Viewを返す
     *
     * @return パンくずリスト情報View
     */
    public static BreadcrumbView getDashboardUserRegist() {
        BreadcrumbView view = new BreadcrumbView();

        Breadcrumb dashboardUserRegist = new Breadcrumb();
        dashboardUserRegist.setViewName("ユーザ作成");
        dashboardUserRegist.setUrl("/accountregist/input");
        dashboardUserRegist.setCurrent(true);
        view.addBreadcrumb(dashboardUserRegist);

        return view;
    }

    /**
     * ユーザ回復画面のパンくずリスト情報Viewを返す
     *
     * @return パンくずリスト情報View
     */
    public static BreadcrumbView getDashboardUserRecovery() {
        BreadcrumbView view = new BreadcrumbView();

        Breadcrumb dashboardUserRecovery = new Breadcrumb();
        dashboardUserRecovery.setViewName("ユーザ回復");
        dashboardUserRecovery.setUrl("/accountrecovery/index");
        dashboardUserRecovery.setCurrent(true);
        view.addBreadcrumb(dashboardUserRecovery);

        return view;
    }

    /**
     * 健康情報ファイル画面のパンくずリスト情報Viewを返す
     *
     * @return パンくずリスト情報View
     */
    public static BreadcrumbView getHealthInfoFile() {
        BreadcrumbView view = getTop(false);

        Breadcrumb healthInfoFile = new Breadcrumb();
        healthInfoFile.setViewName("健康情報ファイル");
        healthInfoFile.setUrl("/healthinfofile/input");
        healthInfoFile.setCurrent(true);
        view.addBreadcrumb(healthInfoFile);

        return view;
    }

    /**
     * カロリー計算画面のパンくずリスト情報Viewを返す
     *
     * @return パンくずリスト情報View
     */
    public static BreadcrumbView getCalorie() {
        BreadcrumbView view = getTop(false);

        Breadcrumb calorie = new Breadcrumb();
        calorie.setViewName("カロリー計算");
        calorie.setUrl("/caloriecalc/index");
        calorie.setCurrent(true);
        view.addBreadcrumb(calorie);

        return view;
    }

    /**
     * 肺活量計算画面のパンくずリスト情報Viewを返す
     *
     * @return パンくずリスト情報View
     */
    public static BreadcrumbView getBreathingcapacity() {
        BreadcrumbView view = getTop(false);

        Breadcrumb breathingcapacity = new Breadcrumb();
        breathingcapacity.setViewName("肺活量計算");
        breathingcapacity.setUrl("/breathingcapacity/index");
        breathingcapacity.setCurrent(true);
        view.addBreadcrumb(breathingcapacity);

        return view;
    }

    /**
     * お知らせ一覧画面のパンくずリスト情報Viewを返す
     *
     * @return パンくずリスト情報View
     */
    public static BreadcrumbView getNewsList() {
        BreadcrumbView view = getTop(false);

        Breadcrumb news = new Breadcrumb();
        news.setViewName("お知らせ");
        news.setUrl("/news/list");
        news.setCurrent(true);
        view.addBreadcrumb(news);

        return view;
    }

    /**
     * 問い合わせ画面のパンくずリスト情報Viewを返す
     *
     * @return パンくずリスト情報View
     */
    public static BreadcrumbView getInquriy() {
        BreadcrumbView view = getTop(false);

        Breadcrumb healthInfo = new Breadcrumb();
        healthInfo.setViewName("問い合わせ");
        healthInfo.setUrl("/inquiry/input");
        healthInfo.setCurrent(true);
        view.addBreadcrumb(healthInfo);

        return view;
    }


    /**
     * 食品検索と詳細の階層を作る。
     *
     * @param detail
     *     詳細画面ならtrue
     * @return 食品照会のパンくず
     */
    public static BreadcrumbView getFood(boolean detail) {
        var view = getTop(false);
        var search = new Breadcrumb();
        search.setViewName("食品検索");
        search.setUrl("/foods");
        search.setCurrent(!detail);
        view.addBreadcrumb(search);
        if (detail) {
            var current = new Breadcrumb();
            current.setViewName("食品詳細");
            current.setCurrent(true);
            view.addBreadcrumb(current);
        }
        return view;
    }

    /**
     * 履歴から食事の入力へ進む階層を作る。
     *
     * @param input
     *     入力画面ならtrue
     * @return 食事のパンくず
     */
    public static BreadcrumbView getMeal(boolean input) {
        var view = getTop(false);
        var history = new Breadcrumb();
        history.setViewName("食事履歴");
        history.setUrl("/meals");
        history.setCurrent(!input);
        view.addBreadcrumb(history);
        if (input) {
            var current = new Breadcrumb();
            current.setViewName("食事登録");
            current.setCurrent(true);
            view.addBreadcrumb(current);
        }
        return view;
    }

    /**
     * 栄養管理から本人の目標設定へ進む階層を作る。
     *
     * @param goals
     *     目標設定画面ならtrue
     * @return 栄養管理のパンくず
     */
    public static BreadcrumbView getNutrition(boolean goals) {
        var view = getTop(false);
        var dashboard = new Breadcrumb();
        dashboard.setViewName("栄養管理");
        dashboard.setUrl("/nutrition");
        dashboard.setCurrent(!goals);
        view.addBreadcrumb(dashboard);
        if (goals) {
            var current = new Breadcrumb();
            current.setViewName("栄養摂取目標設定");
            current.setCurrent(true);
            view.addBreadcrumb(current);
        }
        return view;
    }
}
