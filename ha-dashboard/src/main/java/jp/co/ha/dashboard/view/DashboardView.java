package jp.co.ha.dashboard.view;

import jp.co.ha.common.web.view.BaseView;
import jp.co.ha.common.web.view.BreadcrumbView;

/**
 * ダッシュボードの各画面に対応するテンプレート、リダイレクト先、パンくず情報を定義する。
 *
 * @version 1.0.0
 */
public enum DashboardView implements BaseView {

    /** ログイン画面 */
    LOGIN("login/index", "/login", DashboardBreadcrumbViewFactory.getDefault()),
    /** トップ画面 */
    TOP("login/top", "/top", DashboardBreadcrumbViewFactory.getTop(true)),
    /** AI健康分析と実行確認 */
    AI_HEALTH("aihealth/index", "/ai-health", DashboardBreadcrumbViewFactory.getAiHealth(null)),
    /** AI分析履歴一覧 */
    AI_HEALTH_HISTORY("aihealth/history", "/ai-health/history", DashboardBreadcrumbViewFactory.getAiHealth("AI分析履歴")),
    /** AI分析履歴詳細 */
    AI_HEALTH_DETAIL("aihealth/detail", "/ai-health/history", DashboardBreadcrumbViewFactory.getAiHealth("分析結果の詳細")),
    /** AI利用設定 */
    AI_HEALTH_SETTINGS("aihealth/settings", "/ai-health/settings", DashboardBreadcrumbViewFactory.getAiHealth("AI利用設定")),
    /** 食品検索 */
    FOOD_SEARCH("food/search", "/foods", DashboardBreadcrumbViewFactory.getFood(false)),
    /** 食品詳細 */
    FOOD_DETAIL("food/detail", "/foods", DashboardBreadcrumbViewFactory.getFood(true)),
    /** 食事履歴 */
    MEAL_HISTORY("meal/history", "/meals", DashboardBreadcrumbViewFactory.getMeal(false)),
    /** 食事登録と編集 */
    MEAL_INPUT("meal/input", "/meals/input", DashboardBreadcrumbViewFactory.getMeal(true)),
    /** 摂取量の集計と目標比較 */
    NUTRITION("nutrition/index", "/nutrition", DashboardBreadcrumbViewFactory.getNutrition(false)),
    /** 1日当たりの摂取目標 */
    NUTRITION_GOALS("nutrition/goals", "/nutrition/goals", DashboardBreadcrumbViewFactory.getNutrition(true)),
    /** 運動履歴 */
    WORKOUT_HISTORY("workout/history", "/workouts",
            DashboardBreadcrumbViewFactory.getWorkout("運動履歴")),
    /** 運動登録 */
    WORKOUT_INPUT("workout/input", "/workouts/input",
            DashboardBreadcrumbViewFactory.getWorkout("運動登録")),
    /** トレーニング登録 */
    WORKOUT_TRAINING("workout/input", "/workouts/training",
            DashboardBreadcrumbViewFactory.getWorkout("トレーニング登録")),
    /** 運動詳細 */
    WORKOUT_DETAIL("workout/detail", "/workouts",
            DashboardBreadcrumbViewFactory.getWorkout("運動詳細")),
    /** トレーニング分析 */
    WORKOUT_ANALYSIS("workout/analysis", "/workouts/analysis",
            DashboardBreadcrumbViewFactory.getWorkout("トレーニング分析")),
    /** エラー画面 */
    ERROR("error/index", "/error/index", DashboardBreadcrumbViewFactory.getDefault()),

    /** 健康情報入力画面 */
    HEALTH_INFO_INPUT("healthinfo/input", "/healthinfo/input",
            DashboardBreadcrumbViewFactory.getHealthInfo()),
    /** 健康情報入力確認画面 */
    HEALTH_INFO_CONFIRM("healthinfo/confirm", "/healthinfo/confirm",
            DashboardBreadcrumbViewFactory.getHealthInfo()),
    /** 健康情報入力完了画面 */
    HEALTH_INFO_COMPLETE("healthinfo/complete", "/healthinfo/complete",
            DashboardBreadcrumbViewFactory.getHealthInfo()),

    /** 健康情報照会画面 */
    HEALTH_INFO_REFERNCE("healthinforeference/index", "/healthinforeference/index",
            DashboardBreadcrumbViewFactory.getHealthInfoReference()),
    /** 健康情報詳細画面 */
    HEALTH_INFO_REF_DETAIL("healthinforeference/detail", "/healthinforeference/detail",
            DashboardBreadcrumbViewFactory.getHealthInfoDetail()),

    /** 本人専用の健康情報APIキー管理画面 */
    DASHBOARD_USER_API_KEY("dashboard-user/setting/api-key", "/accountsetting/api-key",
            DashboardBreadcrumbViewFactory.getDashboardUserSetting()),
    /** ユーザ設定入力画面 */
    DASHBOARD_USER_SETTING_INPUT("dashboard-user/setting/input", "/accountsetting/input",
            DashboardBreadcrumbViewFactory.getDashboardUserSetting()),
    /** ユーザ設定入力確認画面 */
    DASHBOARD_USER_SETTING_CONFIRM("dashboard-user/setting/confirm", "/accountsetting/confirm",
            DashboardBreadcrumbViewFactory.getDashboardUserSetting()),
    /** ユーザ設定入力完了画面 */
    DASHBOARD_USER_SETTING_COMPLETE("dashboard-user/setting/complete", "/accountsetting/complete",
            DashboardBreadcrumbViewFactory.getDashboardUserSetting()),

    /** ユーザ作成入力画面 */
    DASHBOARD_USER_REGIST_INPUT("dashboard-user/regist/input", "/accountregist/input",
            DashboardBreadcrumbViewFactory.getDashboardUserRegist()),
    /** ユーザ作成入力確認画面 */
    DASHBOARD_USER_REGIST_CONFIRM("dashboard-user/regist/confirm", "/accountregist/confirm",
            DashboardBreadcrumbViewFactory.getDashboardUserRegist()),
    /** ユーザ作成入力完了画面 */
    DASHBOARD_USER_REGIST_COMPLETE("dashboard-user/regist/complete", "/accountregist/complete",
            DashboardBreadcrumbViewFactory.getDashboardUserRegist()),

    /** ユーザ回復Index画面 */
    DASHBOARD_USER_RECOVERY_INDEX("dashboard-user/recovery/index", "/accountrecovery/index",
            DashboardBreadcrumbViewFactory.getDashboardUserRecovery()),
    /** ユーザ回復入力画面 */
    DASHBOARD_USER_RECOVERY_EDIT("dashboard-user/recovery/edit", "/accountrecovery/edit",
            DashboardBreadcrumbViewFactory.getDashboardUserRecovery()),
    /** ユーザ回復入力確認画面 */
    DASHBOARD_USER_RECOVERY_CONFIRM("dashboard-user/recovery/confirm", "/accountrecovery/confirm",
            DashboardBreadcrumbViewFactory.getDashboardUserRecovery()),

    /** 健康情報ファイル入力画面 */
    HEALTH_INFO_FILE_INPUT("healthinfofile/input", "/healthinfofile/input",
            DashboardBreadcrumbViewFactory.getHealthInfoFile()),
    /** 健康情報ファイル確認画面 */
    HEALTH_INFO_FILE_CONFIRM("healthinfofile/confirm", "/healthinfofile/confirm",
            DashboardBreadcrumbViewFactory.getHealthInfoFile()),
    /** 健康情報ファイル入力完了画面 */
    HEALTH_INFO_FILE_COMPLETE("healthinfofile/complete", "/healthinfofile/complete",
            DashboardBreadcrumbViewFactory.getHealthInfoFile()),

    /** カロリー計算画面 */
    CALORIE_CALC("caloriecalc/index", "/caloriecalc/index",
            DashboardBreadcrumbViewFactory.getCalorie()),

    /** 肺活量計算画面 */
    BREATHING_CAPACITY_CALC("breathingcapacity/index", "/breathingcapacity/index",
            DashboardBreadcrumbViewFactory.getBreathingcapacity()),

    /** お知らせ一覧画面 */
    NEWS_LIST("news/list", "/news/list", DashboardBreadcrumbViewFactory.getNewsList()),

    /** 問い合わせ情報入力画面 */
    INQUIRY_INPUT("inquiry/input", "/inquiry/input",
            DashboardBreadcrumbViewFactory.getInquriy()),
    /** 問い合わせ情報入力確認画面 */
    INQUIRY_CONFIRM("inquiry/confirm", "/inquiry/confirm",
            DashboardBreadcrumbViewFactory.getInquriy()),
    /** 問い合わせ情報入力完了画面 */
    INQUIRY_COMPLETE("inquiry/complete", "/inquiry/complete",
            DashboardBreadcrumbViewFactory.getInquriy());

    /** 画面の描画に使用するテンプレート名 */
    private String name;
    /** 画面にリダイレクトするときの遷移先パス */
    private String redirectPath;
    /** 画面の階層を表示するためのパンくず情報 */
    private BreadcrumbView breadcrumbView;

    /**
     * 画面表示と画面遷移に必要なテンプレート名、パス、パンくず情報を関連付ける。
     *
     * @param name
     *     描画に使用するテンプレート名
     * @param redirectPath
     *     リダイレクトするときの遷移先パス
     * @param breadcrumbView
     *     画面の階層を表示するためのパンくず情報
     */
    private DashboardView(String name, String redirectPath,
            BreadcrumbView breadcrumbView) {
        this.name = name;
        this.redirectPath = redirectPath;
        this.breadcrumbView = breadcrumbView;
    }

    @Override
    public String getName() {
        return this.name;
    }

    @Override
    public String getRedirectPath() {
        return this.redirectPath;
    }

    @Override
    public BreadcrumbView getBreadcrumbView() {
        return this.breadcrumbView;
    }

}
