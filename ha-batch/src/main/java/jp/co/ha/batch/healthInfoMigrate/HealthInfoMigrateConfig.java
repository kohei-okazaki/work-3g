package jp.co.ha.batch.healthInfoMigrate;

import static jp.co.ha.batch.base.BatchConfigConst.HEALTH_INFO_MIGRATE_BATCH_JOB_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.HEALTH_INFO_MIGRATE_BATCH_STEP_NAME;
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
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

import jp.co.ha.batch.base.BatchConfig;
import jp.co.ha.batch.base.DateFormatParameterValidator;
import jp.co.ha.batch.listener.BatchJobListener;
import jp.co.ha.business.api.track.request.HealthInfoMigrateApiRequest;
import jp.co.ha.db.entity.HealthInfo;

/**
 * 登録済みの健康情報を連携APIへ送信するジョブとステップを構成する。<br>
 * <ul>
 * <li>引数1=処理対象年月日(YYYYMMDD)</li>
 * </ul>
 *
 * @version 1.0.0
 */
@Configuration
public class HealthInfoMigrateConfig extends BatchConfig {

    /** オプション-d */
    private static final String OPTION_D = "d";

    /**
     * 健康情報連携バッチJOB
     *
     * @param jobRepository
     *     ジョブとステップの実行メタデータを管理するリポジトリ
     * @param healthInfoMigrateBatchStep
     *     健康情報連携バッチSTEP
     * @param listener
     *     ジョブの実行状況を記録して終了結果を通知するリスナー
     * @return 健康情報連携バッチJOB
     */
    @Bean(HEALTH_INFO_MIGRATE_BATCH_JOB_NAME)
    Job healthInfoMigrateBatchJob(JobRepository jobRepository,
            @Qualifier(HEALTH_INFO_MIGRATE_BATCH_STEP_NAME) Step healthInfoMigrateBatchStep,
            BatchJobListener listener) {
        return new JobBuilder(HEALTH_INFO_MIGRATE_BATCH_JOB_NAME, jobRepository)
                .validator(
                        new DateFormatParameterValidator(OPTION_D, YYYYMMDD_NOSEP, false))
                .listener(listener)
                .start(healthInfoMigrateBatchStep)
                .build();
    }

    /**
     * 健康情報連携バッチSTEP
     *
     * @param reader
     *     連携対象の健康情報をデータベースから読み込むリーダー
     * @param processor
     *     健康情報を連携APIの要求形式に変換するプロセッサー
     * @param writer
     *     健康情報を連携APIへ送信するライター
     * @param jobRepository
     *     ジョブとステップの実行メタデータを管理するリポジトリ
     * @param transactionManager
     *     ステップ処理のトランザクションを管理するコンポーネント
     * @return 健康情報連携バッチSTEP
     */
    @Bean(HEALTH_INFO_MIGRATE_BATCH_STEP_NAME)
    Step healthInfoMigrateBatchStep(
            HealthInfoMigrateReader reader,
            HealthInfoMigrateProcessor processor,
            HealthInfoMigrateWriter writer,
            JobRepository jobRepository,
            PlatformTransactionManager transactionManager) {
        return new StepBuilder(HEALTH_INFO_MIGRATE_BATCH_STEP_NAME, jobRepository)
                .<HealthInfo, HealthInfoMigrateApiRequest> chunk(1)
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
