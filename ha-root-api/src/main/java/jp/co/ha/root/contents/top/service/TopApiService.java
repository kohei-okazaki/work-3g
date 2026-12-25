package jp.co.ha.root.contents.top.service;

import jp.co.ha.root.contents.top.response.TopApiResponse;

/**
 * 運用概要の集計指標、日別グラフ、直近の履歴の応答を組み立てる。
 *
 * @version 1.0.0
 */
public interface TopApiService {

    /**
     * 個別の月切替では対象の系列だけを取得するためのグラフ種別。
     *
     * @version 1.0.0
     */
    public enum Graph {
        /** 既存の初期取得で返す一般利用者と健康情報の両方の登録件数 */
        REGISTRATIONS,
        /** 一般利用者の登録件数 */
        DASHBOARD_USER,
        /** 健康情報の登録件数 */
        HEALTH_INFO,
        /** API 通信件数 */
        API_LOG
    }

    /**
     * 指定された系列を月別のグラフに変換する。
     *
     * @param date
     *     集計年月。未指定の場合は当月
     * @param graph
     *     取得する系列
     * @param response
     *     グラフの設定先
     * @throws java.time.DateTimeException
     *     年月の形式が不正な場合
     */
    void populate(String date, Graph graph, TopApiResponse response);

    /**
     * 全期間の一般利用者数と当日の件数を設定する。
     *
     * @param response
     *     指標の設定先
     */
    void populateSummary(TopApiResponse response);

    /**
     * 最新の問い合わせ、ジョブ実行と API エラーの表示項目を設定する。
     *
     * @param response
     *     履歴の設定先
     */
    void populateRecent(TopApiResponse response);
}
