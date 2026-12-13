package jp.co.ha.batch.analysis;

import static jp.co.ha.business.api.slack.SlackApiComponent.ContentType.BATCH;
import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDD_NOSEP;
import static jp.co.ha.common.util.FileUtil.FileExtension.CSV;
import static jp.co.ha.common.util.FileUtil.FileExtension.GZ;
import static jp.co.ha.common.util.StringUtil.COMMA;
import static jp.co.ha.common.util.StringUtil.THRASH;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;
import java.util.StringJoiner;

import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.listener.StepExecutionListener;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.batch.infrastructure.item.ExecutionContext;
import org.springframework.batch.infrastructure.item.ItemStreamException;
import org.springframework.batch.infrastructure.item.file.FlatFileItemWriter;
import org.springframework.batch.infrastructure.item.file.transform.BeanWrapperFieldExtractor;
import org.springframework.batch.infrastructure.item.file.transform.DelimitedLineAggregator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.stereotype.Component;

import jp.co.ha.batch.base.BatchProperties;
import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.aws.AwsS3Component.AwsS3Key;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.io.file.csv.model.BaseCsvModel;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.common.util.FileUtil;
import jp.co.ha.common.util.StringUtil;

/**
 * 日次分析データをCSVに出力し、ステップ正常終了時に圧縮ファイルをS3とSlackへ連携する。<br>
 *
 * @version 1.0.0
 * @param <T>
 *     CSVモデル型
 */
@Component
@StepScope
public abstract class BaseDailyAnalysisWriter<T extends BaseCsvModel>
        extends FlatFileItemWriter<T> implements StepExecutionListener {

    /** 日次分析ファイルの出力と連携結果を記録するロガー */
    protected final Logger LOG = LoggerFactory.getLogger(this.getClass());

    /** 一時ディレクトリと出力ファイル名の設定 */
    private BatchProperties batchProps;
    /** 圧縮した日次分析ファイルをS3に保存するコンポーネント */
    private AwsS3Component s3;
    /** 圧縮ファイルとアップロード先を通知するコンポーネント */
    private SlackApiComponent slack;
    /** 出力先のS3キーに使用する処理対象日（YYYYMMDD） */
    private String targetDate;
    /** 圧縮前のCSVを出力するローカルパス */
    private Path targetPath;
    /** 正常終了時だけファイルを連携するために参照するステップ実行情報 */
    private StepExecution stepExecution;

    /**
     * 処理対象日とCSV列の設定を受け取り、日次分析ファイルのライターを初期化する。
     *
     * @param batchProps
     *     バッチプロパティファイル
     * @param s3
     *     圧縮した出力ファイルをS3に保存するコンポーネント
     * @param slack
     *     出力ファイルの連携結果をSlackへ通知するコンポーネント
     * @param targetDate
     *     処理対象日
     * @param columnArray
     *     CSV行から値を取り出す項目名の配列
     */
    public BaseDailyAnalysisWriter(BatchProperties batchProps, AwsS3Component s3,
            SlackApiComponent slack, @Value("#{jobParameters[d]}") String targetDate,
            String[] columnArray) {

        super(createLineAggregator(columnArray));

        this.batchProps = batchProps;
        this.s3 = s3;
        this.slack = slack;
        this.targetDate = targetDate;

        init();
    }

    @Override
    public void beforeStep(StepExecution stepExecution) {
        this.stepExecution = stepExecution;
    }

    @Override
    public void open(ExecutionContext executionContext) throws ItemStreamException {

        try {
            String baseDir = getTempDirPath(batchProps);
            FileUtil.mkdir(baseDir);

            // 「テーブル名.csv」 を取得
            targetPath = Paths.get(baseDir, getFileName(batchProps) + CSV);
            LOG.debug("targetPath=%s".formatted(targetPath));

            setResource(new FileSystemResource(targetPath));
        } catch (BaseException e) {
            throw new ItemStreamException(e);
        }
        super.open(executionContext);
    }

    @Override
    public void close() {

        // CSV作成
        super.close();

        try {
            if (Objects.isNull(stepExecution)
                    || stepExecution.getStatus().isUnsuccessful()) {
                // 異常終了時
                LOG.error("stepExecutionが失敗しました。");
                return;
            }

            // 正常終了時

            // 圧縮形式のファイルパスを取得
            Path gzPath = Paths.get(targetPath.toString() + GZ);
            FileUtil.compressGZip(targetPath, gzPath);

            File gzFile = gzPath.toFile();

            // analysis/YYYYMMDD/${table_name}.csv.gz
            String s3key = getS3Key(gzFile);

            s3.putFile(s3key, gzFile);

            // Slack通知
            slack.sendFile(BATCH, gzFile, "S3ファイルアップロード完了. key=" + s3key);

            // ファイル送信が正常終了した場合、ローカルファイルを削除
            Files.deleteIfExists(targetPath);
            Files.deleteIfExists(gzPath);

        } catch (Exception e) {
            LOG.error("gzip圧縮/S3アップロードに失敗しました", e);
        }
    }

    @Override
    public ExitStatus afterStep(StepExecution stepExecution) {
        return stepExecution.getStatus().isUnsuccessful() ? ExitStatus.FAILED
                : ExitStatus.COMPLETED;
    }

    /**
     * 一時ディレクトリパスを返す
     *
     * @param batchProps
     *     バッチプロパティファイル
     * @return 一時ディレクトリパス
     */
    protected abstract String getTempDirPath(BatchProperties batchProps);

    /**
     * ファイル名を返す
     *
     * @param batchProps
     *     バッチプロパティファイル
     * @return ファイル名
     */
    protected abstract String getFileName(BatchProperties batchProps);

    /**
     * CSVのヘッダーに出力する列名を返す。
     *
     * @return ヘッダーに出力する順に並べた列名
     */
    protected abstract String[] getColumnArray();

    /**
     * 指定順にモデルの項目を抽出し、カンマで区切る集約器を作成する。
     *
     * @param <T>
     *     CSVモデル型
     * @param columnArray
     *     CSV行から値を取り出す項目名の配列
     * @return 日次分析モデルをCSVの1行に変換する集約器
     */
    private static <T extends BaseCsvModel> DelimitedLineAggregator<T> createLineAggregator(
            String[] columnArray) {

        BeanWrapperFieldExtractor<T> extractor = new BeanWrapperFieldExtractor<>();
        extractor.setNames(columnArray);

        DelimitedLineAggregator<T> aggregator = new DelimitedLineAggregator<>();
        aggregator.setDelimiter(COMMA);
        aggregator.setFieldExtractor(extractor);

        return aggregator;
    }

    /**
     * 処理対象日を補完し、CSVの出力設定を初期化する。
     */
    private void init() {

        // 対象年月(YYYYMMDD)
        targetDate = StringUtil.isEmpty(targetDate)
                ? DateTimeUtil.toString(DateTimeUtil.getSysDate(), YYYYMMDD_NOSEP)
                : targetDate;

        setName(this.getClass().getSimpleName());
        setAppendAllowed(false);
        setShouldDeleteIfExists(true);
        setSaveState(true);

        setHeaderCallback(writer -> writer.write(String.join(COMMA, getColumnArray())));
    }

    /**
     * 指定されたgzファイルからS3キーを返す<br>
     * S3キー: analysis/YYYYMMDD/${table_name}.csv.gz
     *
     * @param gzFile
     *     gzファイル
     * @return S3キー
     */
    private String getS3Key(File gzFile) {

        return new StringJoiner(THRASH)
                .add(AwsS3Key.DAILY_ANALYSIS.getValue())
                .add(targetDate)
                .add(gzFile.getName())
                .toString();
    }
}
