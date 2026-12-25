package jp.co.ha.db.dto;

import java.time.LocalDateTime;

/**
 * 起動引数を含まないジョブ実行単位の取得結果。
 *
 * @param jobName
 *     ジョブ名
 * @param status
 *     実行状態。未設定の場合は null
 * @param startTime
 *     開始日時。未開始の場合は null
 * @param endTime
 *     終了日時。未終了の場合は null
 * @version 1.0.0
 */
public record RecentJobExecution(String jobName, String status, LocalDateTime startTime, LocalDateTime endTime) {
}
