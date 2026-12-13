package jp.co.ha.batch.analysis;

import static jp.co.ha.batch.base.BatchConfigConst.DAILY_USER_JOB_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.DAILY_USER_STEP_NAME;
import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDD_NOSEP;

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
import jp.co.ha.business.io.file.csv.model.DailyUserCsvModel;
import jp.co.ha.db.entity.custom.CompositeUser;

/**
 * ユーザ情報を日次の分析用CSVとして連携するジョブとステップを構成する。<br>
 * <ul>
 * <li>引数1=処理対象日(YYYYMMDD)</li>
 * </ul>
 * 
 * @version 1.0.0
 */
@Configuration
public class DailyUserConfig extends BatchConfig {

    /** オプション-d */
    private static final String OPTION_D = "d";

    /**
     * 日次ユーザ情報データ分析連携バッチJOB
     *
     * @param jobRepository
     *     ジョブとステップの実行メタデータを管理するリポジトリ
     * @param dailyUserStep
     *     日次ユーザ情報データ分析連携バッチSTEP
     * @param listener
     *     ジョブの実行状況を記録して終了結果を通知するリスナー
     * @return 日次ユーザ情報データ分析連携バッチJOB
     */
    @Bean(DAILY_USER_JOB_NAME)
    Job dailyUserJob(JobRepository jobRepository,
            @Qualifier(DAILY_USER_STEP_NAME) Step dailyUserStep,
            BatchJobListener listener) {
        return new JobBuilder(DAILY_USER_JOB_NAME, jobRepository)
                .validator(
                        new DateFormatParameterValidator(OPTION_D, YYYYMMDD_NOSEP, false))
                .listener(listener)
                .start(dailyUserStep)
                .build();
    }

    /**
     * 日次ユーザ情報データ分析連携バッチSTEP
     *
     * @param reader
     *     ユーザ情報を読み込むリーダー
     * @param processor
     *     ユーザ情報と日付を分析用CSVの形式に整えるプロセッサー
     * @param writer
     *     ユーザ情報のCSV出力と連携を担当するライター
     * @param jobRepository
     *     ジョブとステップの実行メタデータを管理するリポジトリ
     * @param transactionManager
     *     ステップ処理のトランザクションを管理するコンポーネント
     * @return 日次ユーザ情報データ分析連携バッチSTEP
     */
    @Bean(DAILY_USER_STEP_NAME)
    Step dailyUserStep(
            DailyUserReader reader,
            DailyUserProcessor processor,
            DailyUserWriter writer,
            JobRepository jobRepository,
            PlatformTransactionManager transactionManager) {
        return new StepBuilder(DAILY_USER_STEP_NAME, jobRepository)
                .<CompositeUser, DailyUserCsvModel> chunk(1)
                .reader(reader)
                .processor(processor)
                .writer(writer)
                .transactionManager(transactionManager)
                .build();
    }
}
