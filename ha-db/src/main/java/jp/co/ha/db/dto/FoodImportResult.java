package jp.co.ha.db.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 取込試行と対応する版を照合する。版作成前の失敗・重複では版IDと状態は未指定。
 *
 * @param importId
 *     取込ID
 * @param requestId
 *     起動識別子
 * @param jobExecutionId
 *     Spring Batch の実行ID
 * @param retryOf
 *     再試行元の取込ID。初回は未指定
 * @param eventId
 *     配置イベントID。手動時は未指定
 * @param bucketName
 *     S3バケット名。ローカルでは未指定
 * @param objectKey
 *     S3キー。ローカルでは未指定
 * @param s3VersionId
 *     S3バージョンID。ローカルでは未指定
 * @param fileName
 *     取込ファイル名
 * @param targetDate
 *     配置日
 * @param sha256
 *     取得済みファイルのチェックサム。取得前は未指定
 * @param startedAt
 *     取込開始日時
 * @param endedAt
 *     取込終了日時。実行中は未指定
 * @param importStatus
 *     取込結果
 * @param readCount
 *     読込食品数
 * @param insertCount
 *     追加食品数
 * @param updateCount
 *     変更食品数
 * @param skipCount
 *     同一食品数
 * @param errorCount
 *     エラー食品数
 * @param removedCount
 *     廃止食品数
 * @param excludedCount
 *     除外行数
 * @param fileSkipCount
 *     重複ファイル数
 * @param errorLocation
 *     エラー位置。正常時は未指定
 * @param errorReason
 *     エラー理由。正常時は未指定
 * @param versionId
 *     成分表版ID
 * @param versionStatus
 *     版の公開状態
 * @version 1.0.0
 */
public record FoodImportResult(
        Long importId, String requestId, Long jobExecutionId, Long retryOf, String eventId,
        String bucketName, String objectKey, String s3VersionId, String fileName,
        LocalDate targetDate, String sha256, LocalDateTime startedAt, LocalDateTime endedAt,
        String importStatus, int readCount, int insertCount, int updateCount, int skipCount,
        int errorCount, int removedCount, int excludedCount, int fileSkipCount, String errorLocation,
        String errorReason, Long versionId, String versionStatus) {
}
