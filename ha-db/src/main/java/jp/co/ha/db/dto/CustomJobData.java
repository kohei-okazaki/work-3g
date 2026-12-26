package jp.co.ha.db.dto;

import java.time.LocalDateTime;

import jp.co.ha.common.db.annotation.Entity;
import jp.co.ha.common.log.annotation.Mask;

/**
 * バッチ実行履歴と起動パラメータの取得結果。
 *
 * @param jobInstanceId
 *     バッチのジョブインスタンスを識別するID。
 * @param startTime
 *     開始日時
 * @param endTime
 *     終了日時
 * @param status
 *     ステータス
 * @param jobName
 *     job名
 * @param parameterName
 *     パラメータ名
 * @param parameterValue
 *     パラメータ値
 * @version 1.0.0
 */
@Entity
public record CustomJobData(
        long jobInstanceId,
        LocalDateTime startTime,
        LocalDateTime endTime,
        String status,
        String jobName,
        String parameterName,
        @Mask String parameterValue) {

    /**
     * 起動パラメータを取得しない日次分析用の実行履歴を作成する。
     *
     * @param jobInstanceId
     *     ジョブインスタンスID
     * @param startTime
     *     開始日時
     * @param endTime
     *     終了日時
     * @param status
     *     実行状態
     * @param jobName
     *     ジョブ名
     */
    public CustomJobData(long jobInstanceId, LocalDateTime startTime, LocalDateTime endTime,
            String status, String jobName) {
        this(jobInstanceId, startTime, endTime, status, jobName, null, null);
    }

    /** ログに項目の値が展開されるのを防ぐ。 */
    @Override
    public String toString() {
        return "CustomJobData[****]";
    }
}
