package jp.co.ha.batch.analysis;

import static jp.co.ha.batch.base.BatchConfigConst.DAILY_NUTRITION_JOB_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.DAILY_NUTRITION_STEP_NAME;

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.interceptor.DefaultTransactionAttribute;

import jp.co.ha.batch.base.BatchConfig;
import jp.co.ha.batch.base.DailyJobParametersValidator;

/**
 * 食品マスタ4表を日次の分析用CSVとして連携するジョブとステップを構成する。
 *
 * @version 1.0.0
 */
@Configuration
public class DailyNutritionConfig extends BatchConfig {

    /**
     * 再送ごとに別の実行 ID を使い、現在の食品マスタから照合し直す。
     *
     * @param jobRepository
     *     ジョブ管理情報の保存先
     * @param dailyNutritionStep
     *     分析連携ステップ
     * @param validator
     *     処理対象日と実行識別子の検証
     * @return 日次栄養情報データ分析連携ジョブ
     */
    @Bean(DAILY_NUTRITION_JOB_NAME)
    Job dailyNutritionJob(JobRepository jobRepository,
            @Qualifier(DAILY_NUTRITION_STEP_NAME) Step dailyNutritionStep,
            DailyJobParametersValidator validator) {
        return new JobBuilder(DAILY_NUTRITION_JOB_NAME, jobRepository)
                .validator(validator)
                .preventRestart()
                .start(dailyNutritionStep)
                .build();
    }

    /**
     * 照会から4表の転送・照合まで出力間の排他を維持する。
     *
     * @param jobRepository
     *     ステップ管理情報の保存先
     * @param transactionManager
     *     トランザクション管理
     * @param tasklet
     *     分析連携処理
     * @return 分析連携ステップ
     */
    @Bean(DAILY_NUTRITION_STEP_NAME)
    Step dailyNutritionStep(JobRepository jobRepository, PlatformTransactionManager transactionManager,
            DailyNutritionTasklet tasklet) {
        var transaction = new DefaultTransactionAttribute();
        transaction.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        return new StepBuilder(DAILY_NUTRITION_STEP_NAME, jobRepository)
                .tasklet(tasklet, transactionManager)
                .transactionAttribute(transaction)
                .build();
    }
}
