package jp.co.ha.batch.healthInfoFileRegist;

import static jp.co.ha.batch.base.BatchConfigConst.HEALTH_INFO_FILE_REGIST_BATCH_JOB_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.HEALTH_INFO_FILE_REGIST_BATCH_STEP_NAME;

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

import jp.co.ha.batch.base.BatchConfig;
import jp.co.ha.batch.listener.BatchJobListener;
import jp.co.ha.business.api.healthinfoapp.request.HealthInfoRegistApiRequest;

/**
 * 入力ファイルの健康情報を登録APIで一括登録するジョブとステップを構成する。
 *
 * @version 1.0.0
 */
@Configuration
public class HealthInfoFileRegistConfig extends BatchConfig {

    /**
     * 健康情報一括登録バッチJOB
     *
     * @param jobRepository
     *     ジョブとステップの実行メタデータを管理するリポジトリ
     * @param healthInfoFileRegistBatchStep
     *     健康情報一括登録STEP
     * @param listener
     *     ジョブの実行状況を記録して終了結果を通知するリスナー
     * @return 健康情報一括登録バッチJOB
     */
    @Bean(HEALTH_INFO_FILE_REGIST_BATCH_JOB_NAME)
    Job healthInfoFileRegistBatchJob(JobRepository jobRepository,
            @Qualifier(HEALTH_INFO_FILE_REGIST_BATCH_STEP_NAME) Step healthInfoFileRegistBatchStep,
            BatchJobListener listener) {
        return new JobBuilder(HEALTH_INFO_FILE_REGIST_BATCH_JOB_NAME, jobRepository)
                .listener(listener)
                .start(healthInfoFileRegistBatchStep)
                .build();
    }

    /**
     * 健康情報一括登録バッチSTEP
     *
     * @param reader
     *     入力ファイルから健康情報の登録要求を読み込むリーダー
     * @param processor
     *     APIキーを除く登録要求の入力項目を検証するプロセッサー
     * @param writer
     *     登録APIを呼び出して通信ログをキューに送るライター
     * @param jobRepository
     *     ジョブとステップの実行メタデータを管理するリポジトリ
     * @param transactionManager
     *     ステップ処理のトランザクションを管理するコンポーネント
     * @return 健康情報一括登録バッチSTEP
     */
    @Bean(HEALTH_INFO_FILE_REGIST_BATCH_STEP_NAME)
    Step monthlyHealthInfoSummaryStep(
            HealthInfoFileRegistReader reader,
            HealthInfoFileRegistProcessor processor,
            HealthInfoFileRegistWriter writer,
            JobRepository jobRepository,
            PlatformTransactionManager transactionManager) {
        return new StepBuilder(HEALTH_INFO_FILE_REGIST_BATCH_STEP_NAME, jobRepository)
                .<HealthInfoRegistApiRequest, HealthInfoRegistApiRequest> chunk(1)
                .reader(reader)
                .processor(processor)
                .writer(writer)
                .faultTolerant()
                .retry(RestClientException.class)
                .retryLimit(3)
                .skip(HttpClientErrorException.class)
                .skipLimit(10)
                .transactionManager(transactionManager)
                .build();
    }

}
