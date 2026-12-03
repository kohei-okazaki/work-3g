package jp.co.ha.batch.analysis;

import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jp.co.ha.batch.base.BatchProperties;
import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.io.file.csv.model.DailyUserCsvModel;
import jp.co.ha.common.aws.AwsS3Component;

/**
 * ユーザ情報を分析用CSVとして出力し、ステップ完了後に連携する。<br>
 * <ul>
 * <li>日次ユーザ情報CSV作成</li>
 * <li>S3アップロード</li>
 * <li>Slack通知</li>
 * </ul>
 * 
 * @version 1.0.0
 */
@Component
@StepScope
public class DailyUserWriter extends BaseDailyAnalysisWriter<DailyUserCsvModel> {

    /** CSV項目名配列 */
    private static final String[] COLUMN_NAME_ARRAY = new String[] { "seqUserId",
            "genderType", "birthDate", "deleteFlag", "passwordExpire", "remarks",
            "goalWeight", "regDate", "updateDate", "headerFlag", "footerFlag", "maskFlag",
            "enclosureCharFlag" };

    /**
     * ユーザ情報の分析項目をCSV列として設定する。
     * 
     * @param batchProps
     *     バッチプロパティファイル
     * @param s3
     *     圧縮した出力ファイルをS3に保存するコンポーネント
     * @param slack
     *     出力ファイルの連携結果をSlackへ通知するコンポーネント
     * @param targetDate
     *     処理対象日
     */
    public DailyUserWriter(BatchProperties batchProps, AwsS3Component s3,
            SlackApiComponent slack, @Value("#{jobParameters[d]}") String targetDate) {
        super(batchProps, s3, slack, targetDate, COLUMN_NAME_ARRAY);
    }

    @Override
    public String getTempDirPath(BatchProperties batchProps) {
        return batchProps.getDailyUserAnalysis().getTempDirPath();
    }

    @Override
    public String getFileName(BatchProperties batchProps) {
        return batchProps.getDailyUserAnalysis().getFileName();
    }

    @Override
    public String[] getColumnArray() {
        return COLUMN_NAME_ARRAY;
    }

}
