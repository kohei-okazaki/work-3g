package jp.co.ha.common.web.view;

import java.util.ArrayList;
import java.util.List;

/**
 * パンくずView情報
 *
 * @version 1.0.0
 */
public class BreadcrumbView {

    /** パンくずリスト */
    private List<Breadcrumb> breadcrumbList = new ArrayList<>();

    /**
     * breadcrumbListを返す
     *
     * @return 画面までの経路を順番に表すパンくず項目
     */
    public List<Breadcrumb> getBreadcrumbList() {
        return breadcrumbList;
    }

    /**
     * breadcrumbListを設定する
     *
     * @param breadcrumbList
     *     パンくずリスト
     */
    public void setBreadcrumbList(List<Breadcrumb> breadcrumbList) {
        this.breadcrumbList = breadcrumbList;
    }

    /**
     * パンくずリストに追加
     *
     * @param breadcrumb
     *     パンくず情報
     */
    public void addBreadcrumb(Breadcrumb breadcrumb) {
        this.breadcrumbList.add(breadcrumb);
    }

    /**
     * パンくず情報
     *
     * @version 1.0.0
     */
    public static class Breadcrumb {

        /** 遷移先名 */
        private String viewName;
        /** パンくずリストの項目が指す画面へのリンク先。 */
        private String url;
        /** 現在地 */
        private boolean isCurrent = false;

        /**
         * viewNameを返す
         *
         * @return パンくず項目に表示する画面名
         */
        public String getViewName() {
            return viewName;
        }

        /**
         * viewNameを設定する
         *
         * @param viewName
         *     遷移先名
         */
        public void setViewName(String viewName) {
            this.viewName = viewName;
        }

        /**
         * urlを返す
         *
         * @return パンくず項目を選んだときの遷移先URL
         */
        public String getUrl() {
            return url;
        }

        /**
         * urlを設定する
         *
         * @param url
         *     パンくずリストのリンク先URL
         */
        public void setUrl(String url) {
            this.url = url;
        }

        /**
         * isCurrentを返す
         *
         * @return 現在表示中の画面を示す項目の場合は{@code true}
         */
        public boolean isCurrent() {
            return isCurrent;
        }

        /**
         * isCurrentを設定する
         *
         * @param isCurrent
         *     現在地
         */
        public void setCurrent(boolean isCurrent) {
            this.isCurrent = isCurrent;
        }

    }
}
