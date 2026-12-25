package jp.co.ha.business.top.dto;

/**
 * 未対応問い合わせの通知とは独立して集計する運用指標。
 *
 * @param dashboardUserCount
 *     未削除の一般利用者総数
 * @param healthInfoCount
 *     当日の健康情報登録件数
 * @param apiErrorCount
 *     当日に要求を送信した API エラー件数
 * @param failedJobCount
 *     当日に異常終了したジョブ実行件数
 * @version 1.0.0
 */
public record OperationSummary(long dashboardUserCount, long healthInfoCount,
        long apiErrorCount, long failedJobCount) {
}
