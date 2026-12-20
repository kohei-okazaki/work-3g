package jp.co.ha.root.contents.top.service;

import jp.co.ha.root.contents.top.response.TopApiResponse;

/**
 * 管理画面の集計期間とグラフの組み立て。
 *
 * @version 1.0.0
 */
public interface TopApiService {

    /**
     * 指定された系列を月別のグラフに変換する。
     *
     * @param date
     *     集計年月。未指定の場合は当月
     * @param accounts
     *     利用者を含めるか
     * @param records
     *     健康情報を含めるか
     * @param response
     *     グラフの設定先
     */
    void populate(String date, boolean accounts, boolean records, TopApiResponse response);
}
