package jp.co.ha.batch.datapurge;

import static jp.co.ha.batch.base.BatchConfigConst.DATA_PURGE_BACTH_JOB_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.DATA_PURGE_BACTH_STEP_NAME;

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
import jp.co.ha.batch.listener.BatchJobListener;

/**
 * 保存期限を過ぎた論理削除済みデータを削除するジョブとステップを構成する。
 * 
 * @version 1.0.0
 */
@Configuration
public class DataPurgeConfig extends BatchConfig {

    /** データパージ処理-tasklet */
    private final DataPurgeTasklet dataPurgeTasklet;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param dataPurgeTasklet
     *     データパージ処理-tasklet
     */
    public DataPurgeConfig(DataPurgeTasklet dataPurgeTasklet) {
        this.dataPurgeTasklet = dataPurgeTasklet;
    }

    /**
     * 期限切れデータを削除するジョブ
     *
     * @param jobRepository
     *     ジョブとステップの実行メタデータを管理するリポジトリ
     * @param dataPurgeBatchStep
     *     期限切れデータの削除を実行するステップ
     * @param listener
     *     ジョブの実行状況を記録して終了結果を通知するリスナー
     * @return 期限切れデータを削除するジョブ
     */
    @Bean(DATA_PURGE_BACTH_JOB_NAME)
    Job awsSqsImportBatchJob(JobRepository jobRepository,
            @Qualifier(DATA_PURGE_BACTH_STEP_NAME) Step dataPurgeBatchStep,
            BatchJobListener listener) {
        return new JobBuilder(DATA_PURGE_BACTH_JOB_NAME, jobRepository)
                .listener(listener)
                .start(dataPurgeBatchStep)
                .build();
    }

    /**
     * データパージバッチSTEP
     *
     * @param jobRepository
     *     ジョブとステップの実行メタデータを管理するリポジトリ
     * @param transactionManager
     *     ステップ処理のトランザクションを管理するコンポーネント
     * @return データパージバッチSTEP
     */
    @Bean(DATA_PURGE_BACTH_STEP_NAME)
    Step awsSqsImportBatchStep(JobRepository jobRepository,
            PlatformTransactionManager transactionManager) {
        return new StepBuilder(DATA_PURGE_BACTH_STEP_NAME, jobRepository)
                .tasklet(dataPurgeTasklet, transactionManager)
                .build();
    }

}
