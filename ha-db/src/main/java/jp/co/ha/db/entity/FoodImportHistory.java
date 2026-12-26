package jp.co.ha.db.entity;

import java.time.LocalDate;

/**
 * 取込開始時に確定する入力元と実行識別子を保持する。
 *
 * @version 1.0.0
 */
public class FoodImportHistory {

    /** 取込ID */
    private Long importId;
    /** 起動識別子 */
    private final String requestId;
    /** Spring Batch の実行ID */
    private final Long jobExecutionId;
    /** 再試行元の取込ID。初回は未指定 */
    private final Long retryOf;
    /** 配置イベントID。手動時は未指定 */
    private final String eventId;
    /** S3バケット名。ローカルでは未指定 */
    private final String bucketName;
    /** S3キー。ローカルでは未指定 */
    private final String objectKey;
    /** S3バージョンID。ローカルでは未指定 */
    private final String s3VersionId;
    /** 取込ファイル名 */
    private final String fileName;
    /** 配置日 */
    private final LocalDate targetDate;

    /**
     * 採番前の登録内容を保持する。
     *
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
     */
    public FoodImportHistory(
            String requestId, Long jobExecutionId, Long retryOf, String eventId, String bucketName,
            String objectKey, String s3VersionId, String fileName, LocalDate targetDate) {
        this.requestId = requestId;
        this.jobExecutionId = jobExecutionId;
        this.retryOf = retryOf;
        this.eventId = eventId;
        this.bucketName = bucketName;
        this.objectKey = objectKey;
        this.s3VersionId = s3VersionId;
        this.fileName = fileName;
        this.targetDate = targetDate;
    }

    /**
     * 取込IDを返す。
     *
     * @return 取込ID
     */
    public Long getImportId() {
        return importId;
    }

    /**
     * 起動識別子を返す。
     *
     * @return 起動識別子
     */
    public String getRequestId() {
        return requestId;
    }

    /**
     * Spring Batch の実行IDを返す。
     *
     * @return Spring Batch の実行ID
     */
    public Long getJobExecutionId() {
        return jobExecutionId;
    }

    /**
     * 再試行元の取込IDを返す。
     *
     * @return 再試行元の取込ID。初回は未指定
     */
    public Long getRetryOf() {
        return retryOf;
    }

    /**
     * 配置イベントIDを返す。
     *
     * @return 配置イベントID。手動時は未指定
     */
    public String getEventId() {
        return eventId;
    }

    /**
     * S3バケット名を返す。
     *
     * @return S3バケット名。ローカルでは未指定
     */
    public String getBucketName() {
        return bucketName;
    }

    /**
     * S3キーを返す。
     *
     * @return S3キー。ローカルでは未指定
     */
    public String getObjectKey() {
        return objectKey;
    }

    /**
     * S3バージョンIDを返す。
     *
     * @return S3バージョンID。ローカルでは未指定
     */
    public String getS3VersionId() {
        return s3VersionId;
    }

    /**
     * 取込ファイル名を返す。
     *
     * @return 取込ファイル名
     */
    public String getFileName() {
        return fileName;
    }

    /**
     * 配置日を返す。
     *
     * @return 配置日
     */
    public LocalDate getTargetDate() {
        return targetDate;
    }

    /**
     * JDBC の採番結果を設定する。
     *
     * @param importId
     *     取込ID
     */
    public void setImportId(Long importId) {
        this.importId = importId;
    }
}
