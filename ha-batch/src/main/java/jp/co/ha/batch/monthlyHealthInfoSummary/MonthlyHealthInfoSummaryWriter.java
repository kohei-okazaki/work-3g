package jp.co.ha.batch.monthlyHealthInfoSummary;

import static jp.co.ha.business.api.slack.SlackApiComponent.ContentType.*;
import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.*;
import static jp.co.ha.common.util.FileUtil.FileExtension.*;
import static jp.co.ha.common.util.StringUtil.*;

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
import jp.co.ha.business.io.file.csv.model.MonthlyHealthInfoSummaryModel;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.aws.AwsS3Component.AwsS3Key;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.common.util.FileUtil;

/**
 * 月次健康情報をCSVに出力し、ステップ正常終了時に圧縮ファイルを連携する。<br>
 * <ul>
 * <li>月次健康情報集計CSV作成</li>
 * <li>S3アップロード</li>
 * <li>Slack通知</li>
 * </ul>
 * 
 * @version 1.0.0
 */
@Component
@StepScope
public class MonthlyHealthInfoSummaryWriter
        extends FlatFileItemWriter<MonthlyHealthInfoSummaryModel>
        implements StepExecutionListener {

    /** 月次集計ファイルの出力と連携結果を記録するロガー */
    private static final Logger LOG = LoggerFactory
            .getLogger(MonthlyHealthInfoSummaryWriter.class);
    /** CSV項目名配列 */
    private static final String[] COLUMN_NAME_ARRAY = new String[] {
            "seqUserId", "height", "weight", "bmi", "standardWeight",
            "healthInfoRegDate", "seqBmiRangeMtId", "regDate", "updateDate"
    };

    /** バッチプロパティファイル */
    private BatchProperties prop;
    /** 圧縮した月次集計ファイルをS3に保存するコンポーネント */
    private AwsS3Component s3;
    /** 圧縮ファイルとアップロード先を通知するコンポーネント */
    private SlackApiComponent slack;
    /** 処理対象年月 */
    private String targetDate;
    /** 出力対象パス */
    private Path targetPath;
    /** 正常終了時だけファイルを連携するために参照するステップ実行情報 */
    private StepExecution stepExecution;

    /**
     * 対象月とファイル連携先を受け取り、月次集計CSVの出力を設定する。
     * 
     * @param prop
     *     健康情報設定ファイル
     * @param s3
     *     圧縮した出力ファイルをS3に保存するコンポーネント
     * @param slack
     *     出力ファイルの連携結果をSlackへ通知するコンポーネント
     * @param targetDate
     *     処理対象年月
     */
    public MonthlyHealthInfoSummaryWriter(
            BatchProperties prop,
            AwsS3Component s3,
            SlackApiComponent slack,
            @Value("#{jobParameters[m]}") String targetDate) {

        super(createLineAggregator());

        this.prop = prop;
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
            String baseDir = prop.getMonthlyHealthInfoSummary().getTempDirPath();
            FileUtil.mkdir(baseDir);

            targetPath = Paths.get(baseDir, targetDate + CSV);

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
                return;
            }

            // 正常終了時
            Path gzPath = Paths.get(targetPath.toString() + GZ);
            FileUtil.compressGZip(targetPath, gzPath);

            File gzFile = gzPath.toFile();
            StringJoiner s3Path = new StringJoiner(THRASH)
                    .add(AwsS3Key.MONTHLY_HEALTHINFO_SUMMARY.getValue())
                    .add("year=" + gzFile.getName().substring(0, 4))
                    .add(gzFile.getName());
            String s3key = s3Path.toString();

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
     * 初期化処理
     */
    private void init() {

        // 対象年月(YYYYMM)
        targetDate = isEmpty(targetDate)
                ? DateTimeUtil.toString(DateTimeUtil.getSysDate(), YYYYMM_NOSEP)
                : targetDate;

        setName(this.getClass().getSimpleName());
        setAppendAllowed(false);
        setShouldDeleteIfExists(true);
        setShouldDeleteIfEmpty(false);
        setSaveState(true);

        // BeanWrapperFieldExtractor<MonthlyHealthInfoSummaryModel> extractor =
        // new BeanWrapperFieldExtractor<>();
        // extractor.setNames(COLUMN_NAME_ARRAY);
        //
        // DelimitedLineAggregator<MonthlyHealthInfoSummaryModel> aggregator =
        // new DelimitedLineAggregator<>();
        // aggregator.setDelimiter(COMMA);
        // aggregator.setFieldExtractor(extractor);
        //
        // setLineAggregator(aggregator);

        setHeaderCallback(writer -> writer.write(String.join(COMMA, COLUMN_NAME_ARRAY)));
    }

    /**
     * 指定した項目順で月次集計モデルをCSVの行にする集約器を作成する。
     * 
     * @return 月次集計モデルをカンマ区切りの行に変換する集約器
     */
    private static DelimitedLineAggregator<MonthlyHealthInfoSummaryModel> createLineAggregator() {

        BeanWrapperFieldExtractor<MonthlyHealthInfoSummaryModel> extractor = new BeanWrapperFieldExtractor<>();
        extractor.setNames(COLUMN_NAME_ARRAY);

        DelimitedLineAggregator<MonthlyHealthInfoSummaryModel> aggregator = new DelimitedLineAggregator<>();
        aggregator.setDelimiter(COMMA);
        aggregator.setFieldExtractor(extractor);

        return aggregator;
    }

}
