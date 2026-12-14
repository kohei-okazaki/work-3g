package jp.co.ha.batch.sqsImport;

import static jp.co.ha.batch.base.BatchConfigConst.AWS_SQS_IMPORT_BATCH_JOB_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.AWS_SQS_IMPORT_BATCH_STEP_NAME;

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
 * SQSからAPI通信ログを取り込むジョブとステップを構成する。
 * 
 * @version 1.0.0
 */
@Configuration
public class AwsSqsImportConfig extends BatchConfig {

    /** API_LOG用AWS SQS取込-tasklet */
    private final ApiLogSqsImportTasklet apiLogSqsImportTasklet;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param apiLogSqsImportTasklet
     *     API_LOG用AWS SQS取込-tasklet
     */
    public AwsSqsImportConfig(ApiLogSqsImportTasklet apiLogSqsImportTasklet) {
        this.apiLogSqsImportTasklet = apiLogSqsImportTasklet;
    }

    /**
     * AWS SQS取込バッチJOB
     *
     * @param jobRepository
     *     ジョブとステップの実行メタデータを管理するリポジトリ
     * @param queueImportStep
     *     AWS SQS取込STEP
     * @param listener
     *     ジョブの実行状況を記録して終了結果を通知するリスナー
     * @return AWS SQS取込バッチJOB
     */
    @Bean(AWS_SQS_IMPORT_BATCH_JOB_NAME)
    Job awsSqsImportBatchJob(JobRepository jobRepository,
            @Qualifier(AWS_SQS_IMPORT_BATCH_STEP_NAME) Step queueImportStep,
            BatchJobListener listener) {
        return new JobBuilder(AWS_SQS_IMPORT_BATCH_JOB_NAME, jobRepository)
                .listener(listener)
                .start(queueImportStep)
                .build();
    }

    /**
     * AWS SQS取込バッチSTEP
     *
     * @param jobRepository
     *     ジョブとステップの実行メタデータを管理するリポジトリ
     * @param transactionManager
     *     ステップ処理のトランザクションを管理するコンポーネント
     * @return AWS SQS取込バッチSTEP
     */
    @Bean(AWS_SQS_IMPORT_BATCH_STEP_NAME)
    Step awsSqsImportBatchStep(JobRepository jobRepository,
            PlatformTransactionManager transactionManager) {
        return new StepBuilder(AWS_SQS_IMPORT_BATCH_STEP_NAME, jobRepository)
                .tasklet(apiLogSqsImportTasklet, transactionManager)
                .build();
    }
}
