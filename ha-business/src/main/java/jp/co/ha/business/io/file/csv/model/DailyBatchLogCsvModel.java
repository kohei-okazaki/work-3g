package jp.co.ha.business.io.file.csv.model;

import org.apache.commons.csv.CSVFormat;

/**
 * 日次バッチ起動ログデータ分析連携CSV Model
 *
 * @version 1.0.0
 */
public class DailyBatchLogCsvModel {

    /** バッチで明細より先に出力する列名 */
    public static final String HEADER = CSVFormat.RFC4180.format(
            "jobInstanceId", "jobName", "startDate", "endDate");

    /** 起動ログの集計対象となるバッチジョブインスタンスの識別子 */
    private long jobInstanceId;
    /** 開始日時 */
    private String startDate;
    /** 終了日時 */
    private String endDate;
    /** Job名 */
    private String jobName;

    /**
     * JobInstanceIdを返す
     *
     * @return 起動ログに記録するバッチジョブインスタンスの識別子
     */
    public long getJobInstanceId() {
        return jobInstanceId;
    }

    /**
     * JobInstanceIdを設定する
     *
     * @param jobInstanceId
     *     起動ログに記録するバッチジョブインスタンスの識別子
     */
    public void setJobInstanceId(long jobInstanceId) {
        this.jobInstanceId = jobInstanceId;
    }

    /**
     * 開始日時を返す
     *
     * @return バッチジョブの実行開始日時
     */
    public String getStartDate() {
        return startDate;
    }

    /**
     * 開始日時を設定する
     *
     * @param startDate
     *     開始日時
     */
    public void setStartDate(String startDate) {
        this.startDate = startDate;
    }

    /**
     * 終了日時を返す
     *
     * @return バッチジョブの実行終了日時
     */
    public String getEndDate() {
        return endDate;
    }

    /**
     * 終了日時を設定する
     *
     * @param endDate
     *     終了日時
     */
    public void setEndDate(String endDate) {
        this.endDate = endDate;
    }

    /**
     * Job名を返す
     *
     * @return 起動ログに記録されたバッチジョブの名前
     */
    public String getJobName() {
        return jobName;
    }

    /**
     * Job名を設定する
     *
     * @param jobName
     *     Job名
     */
    public void setJobName(String jobName) {
        this.jobName = jobName;
    }

    /**
     * バッチが改行を付加するため、レコード区切りを含めずに列順を固定して整形する。
     *
     * @return CSVの明細1件
     */
    public String toCsvLine() {
        return CSVFormat.RFC4180.format(
                jobInstanceId, jobName, startDate, endDate);
    }
}
