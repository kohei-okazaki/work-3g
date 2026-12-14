package jp.co.ha.batch.monthlyHealthInfoSummary;

import static jp.co.ha.batch.base.BatchConfigConst.MONTHLY_HEALTH_INFO_SUMMARY_BACTH_STEP_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.MONTHLY_HEALTH_INFO_SUMMARY_BATCH_JOB_NAME;
import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMM_NOSEP;

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

import jp.co.ha.batch.base.BatchConfig;
import jp.co.ha.batch.base.DateFormatParameterValidator;
import jp.co.ha.batch.listener.BatchJobListener;
import jp.co.ha.business.io.file.csv.model.MonthlyHealthInfoSummaryModel;
import jp.co.ha.db.entity.HealthInfo;

/**
 * 月次の健康情報集計ファイルを作成して連携するジョブとステップを構成する。<br>
 * <ul>
 * <li>引数1=処理対象年月(YYYYMM)</li>
 * </ul>
 * 
 * @version 1.0.0
 */
@Configuration
public class MonthlyHealthInfoSummaryConfig extends BatchConfig {

    /** オプション-m */
    private static final String OPTION_M = "m";

    /**
     * 月次健康情報集計バッチJOB
     *
     * @param jobRepository
     *     ジョブとステップの実行メタデータを管理するリポジトリ
     * @param monthlyHealthInfoSummaryBatchStep
     *     月次健康情報集計バッチSTEP
     * @param listener
     *     ジョブの実行状況を記録して終了結果を通知するリスナー
     * @return 月次健康情報集計バッチJOB
     */
    @Bean(MONTHLY_HEALTH_INFO_SUMMARY_BATCH_JOB_NAME)
    Job monthlyHealthInfoSummaryBatchJob(JobRepository jobRepository,
            @Qualifier(MONTHLY_HEALTH_INFO_SUMMARY_BACTH_STEP_NAME) Step monthlyHealthInfoSummaryBatchStep,
            BatchJobListener listener) {
        return new JobBuilder(MONTHLY_HEALTH_INFO_SUMMARY_BATCH_JOB_NAME, jobRepository)
                .validator(
                        new DateFormatParameterValidator(OPTION_M, YYYYMM_NOSEP, false))
                .listener(listener)
                .start(monthlyHealthInfoSummaryBatchStep)
                .build();
    }

    /**
     * 月次健康情報集計バッチSTEP
     *
     * @param reader
     *     集計対象期間の健康情報を読み込むリーダー
     * @param processor
     *     健康情報を月次集計用CSVの行データに変換するプロセッサー
     * @param writer
     *     月次集計CSVの出力と連携を担当するライター
     * @param jobRepository
     *     ジョブとステップの実行メタデータを管理するリポジトリ
     * @param transactionManager
     *     ステップ処理のトランザクションを管理するコンポーネント
     * @return 月次健康情報集計バッチSTEP
     */
    @Bean(MONTHLY_HEALTH_INFO_SUMMARY_BACTH_STEP_NAME)
    Step monthlyHealthInfoSummaryBatchStep(
            MonthlyHealthInfoSummaryReader reader,
            MonthlyHealthInfoSummaryProcessor processor,
            MonthlyHealthInfoSummaryWriter writer,
            JobRepository jobRepository,
            PlatformTransactionManager transactionManager) {
        return new StepBuilder(MONTHLY_HEALTH_INFO_SUMMARY_BACTH_STEP_NAME, jobRepository)
                .<HealthInfo, MonthlyHealthInfoSummaryModel> chunk(1)
                .reader(reader)
                .processor(processor)
                .writer(writer)
                .transactionManager(transactionManager)
                .build();
    }
}
