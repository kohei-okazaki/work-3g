package jp.co.ha.batch.nutrition;

import static jp.co.ha.batch.base.BatchConfigConst.NUTRITION_EXPORT_JOB_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.NUTRITION_EXPORT_STEP_NAME;

import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.batch.autoconfigure.JobExecutionEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.interceptor.DefaultTransactionAttribute;

import jp.co.ha.batch.base.BatchConfig;
import jp.co.ha.batch.base.DailyJobParametersValidator;

/**
 * 食品マスタの分析連携ジョブを構成する。
 *
 * @version 1.0.0
 */
@Configuration
public class NutritionExportConfig extends BatchConfig {

    /**
     * 再送ごとに別の実行 ID を使い、現在の食品マスタから照合し直す。
     *
     * @param repository
     *     ジョブ管理情報の保存先
     * @param step
     *     分析連携ステップ
     * @param validator
     *     処理対象日と実行識別子の検証
     * @return 栄養情報ファイル連携ジョブ
     */
    @Bean(NUTRITION_EXPORT_JOB_NAME)
    Job nutritionExportBatchJob(JobRepository repository, @Qualifier(NUTRITION_EXPORT_STEP_NAME) Step step,
            DailyJobParametersValidator validator) {
        return new JobBuilder(NUTRITION_EXPORT_JOB_NAME, repository)
                .validator(validator).preventRestart().start(step).build();
    }

    /**
     * 照会から4表の転送・照合まで出力間の排他を維持する。
     *
     * @param repository
     *     ステップ管理情報の保存先
     * @param manager
     *     トランザクション管理
     * @param tasklet
     *     分析連携処理
     * @return 分析連携ステップ
     */
    @Bean(NUTRITION_EXPORT_STEP_NAME)
    Step nutritionExportStep(JobRepository repository, PlatformTransactionManager manager,
            NutritionExportTasklet tasklet) {
        var transaction = new DefaultTransactionAttribute();
        transaction.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        return new StepBuilder(NUTRITION_EXPORT_STEP_NAME, repository).tasklet(tasklet, manager)
                .transactionAttribute(transaction).build();
    }

    /**
     * 異常終了を起動シェルと ECS に伝える。
     *
     * @param event
     *     起動ランナーが受け取った実行結果
     * @throws IllegalStateException
     *     出力ジョブが正常終了しなかった場合
     */
    @EventListener
    void verifyExportExit(JobExecutionEvent event) {
        var execution = event.getJobExecution();
        if (NUTRITION_EXPORT_JOB_NAME.equals(execution.getJobInstance().getJobName())
                && execution.getStatus() != BatchStatus.COMPLETED) {
            throw new IllegalStateException("栄養情報出力が異常終了しました。jobExecutionId=" + execution.getId());
        }
    }
}
