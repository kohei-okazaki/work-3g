package jp.co.ha.business.top.service;

import java.time.YearMonth;
import java.util.List;

import jp.co.ha.business.top.dto.OperationSummary;
import jp.co.ha.business.top.dto.RecentOperations;
import jp.co.ha.db.dto.CompositeMonthlyRegData;

/**
 * 管理者の運用概要に必要な集計と直近の履歴を取得する。
 *
 * @version 1.0.0
 */
public interface OperationOverviewService {

    /**
     * 利用者総数と日本時間の本日の運用指標を取得する。
     *
     * @return 登録件数とエラー件数
     */
    OperationSummary summary();

    /**
     * ステータス未確定の通信を含め、送信日ごとの通信件数を取得する。
     *
     * @param month
     *     集計対象の年月
     * @return 通信のあった日と件数
     */
    List<CompositeMonthlyRegData> apiRequests(YearMonth month);

    /**
     * 問い合わせ、ジョブ実行、API エラーの要約を取得する。
     *
     * @return 項目ごとに最新5件までの検索結果
     */
    RecentOperations recent();
}
