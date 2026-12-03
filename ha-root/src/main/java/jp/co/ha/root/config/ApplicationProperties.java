package jp.co.ha.root.config;

/**
 * 管理画面の URL と画面ごとのページ件数を、呼び出し元に提供する。
 *
 * @version 1.0.0
 */
public class ApplicationProperties {

    /** CORS で許可する管理画面の URL */
    private String frontUrl;

    /** お知らせ一覧のページ分割に用いる件数 */
    private int newsPage;

    /** メモ一覧のページ分割に用いる件数 */
    private int notePage;

    /** アプリ利用者一覧のページ分割に用いる件数 */
    private int accountPage;

    /** API ログ一覧のページ分割に用いる件数 */
    private int apiPage;

    /** 健康情報一覧のページ分割に用いる件数 */
    private int healthinfoPage;

    /** 問い合わせ一覧のページ分割に用いる件数 */
    private int inquiryPage;

    /** バッチ実行履歴一覧のページ分割に用いる件数 */
    private int jobPage;

    /**
     * Front画面URLを返す
     *
     * @return CORS で許可する管理画面の URL
     */
    public String getFrontUrl() {
        return frontUrl;
    }

    /**
     * Front画面URLを設定する
     *
     * @param frontUrl
     *     Front画面URL
     */
    public void setFrontUrl(String frontUrl) {
        this.frontUrl = frontUrl;
    }

    /**
     * 1ページあたりの件数を返す
     *
     * @return お知らせ一覧の 1 ページあたりの件数
     */
    public int getNewsPage() {
        return newsPage;
    }

    /**
     * 1ページあたりの件数を設定する
     *
     * @param newsPage
     *     1ページあたりの件数
     */
    public void setNewsPage(int newsPage) {
        this.newsPage = newsPage;
    }

    /**
     * 1ページあたりの件数を返す
     *
     * @return メモ一覧の 1 ページあたりの件数
     */
    public int getNotePage() {
        return notePage;
    }

    /**
     * 1ページあたりの件数を設定する
     *
     * @param notePage
     *     1ページあたりの件数
     */
    public void setNotePage(int notePage) {
        this.notePage = notePage;
    }

    /**
     * 1ページあたりの件数を返す
     *
     * @return アプリ利用者一覧の 1 ページあたりの件数
     */
    public int getAccountPage() {
        return accountPage;
    }

    /**
     * 1ページあたりの件数を設定する
     *
     * @param accountPage
     *     1ページあたりの件数
     */
    public void setAccountPage(int accountPage) {
        this.accountPage = accountPage;
    }

    /**
     * 1ページあたりの件数を返す
     *
     * @return API ログ一覧の 1 ページあたりの件数
     */
    public int getApiPage() {
        return apiPage;
    }

    /**
     * 1ページあたりの件数を設定する
     *
     * @param apiPage
     *     1ページあたりの件数
     */
    public void setApiPage(int apiPage) {
        this.apiPage = apiPage;
    }

    /**
     * 1ページあたりの件数を返す
     *
     * @return 健康情報一覧の 1 ページあたりの件数
     */
    public int getHealthinfoPage() {
        return healthinfoPage;
    }

    /**
     * 1ページあたりの件数を設定する
     *
     * @param healthinfoPage
     *     1ページあたりの件数
     */
    public void setHealthinfoPage(int healthinfoPage) {
        this.healthinfoPage = healthinfoPage;
    }

    /**
     * 1ページあたりの件数を返す
     *
     * @return 問い合わせ一覧の 1 ページあたりの件数
     */
    public int getInquiryPage() {
        return inquiryPage;
    }

    /**
     * 1ページあたりの件数を設定する
     *
     * @param inquiryPage
     *     1ページあたりの件数
     */
    public void setInquiryPage(int inquiryPage) {
        this.inquiryPage = inquiryPage;
    }

    /**
     * 1ページあたりの件数を返す
     * 
     * @return バッチ実行履歴一覧の 1 ページあたりの件数
     */
    public int getJobPage() {
        return jobPage;
    }

    /**
     * 1ページあたりの件数を設定する
     * 
     * @param jobPage
     *     1ページあたりの件数
     */
    public void setJobPage(int jobPage) {
        this.jobPage = jobPage;
    }

}
