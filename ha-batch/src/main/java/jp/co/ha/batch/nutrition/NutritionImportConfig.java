package jp.co.ha.batch.nutrition;

import static jp.co.ha.batch.base.BatchConfigConst.NUTRITION_EXPORT_JOB_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.NUTRITION_IMPORT_JOB_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.NUTRITION_IMPORT_STEP_NAME;

import java.time.LocalDate;

import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.batch.autoconfigure.JobExecutionEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;
import org.springframework.context.event.EventListener;
import org.springframework.transaction.PlatformTransactionManager;

import jp.co.ha.batch.base.BatchConfig;

/**
 * 栄養情報取込ジョブと承認済み原本、新規公開時の分析連携を構成する。
 *
 * @version 1.0.0
 */
@Configuration
public class NutritionImportConfig extends BatchConfig {

    /**
     * 調査済みの本表第2章と訂正情報を登録する。
     *
     * @param sourceUrl
     *     版に保存する出典リンク
     * @return 承認済みの原本定義
     */
    @Bean
    FoodTableRevision march2026Revision(@Value("${ha-batch.nutrition-import.source-url}") String sourceUrl) {
        return new FoodTableRevision("20260327-mxt_kagsei-mext-000029402_02.xlsx", FoodTableLayout.SHA256,
                FoodTableLayout.UPDATED_ON, LocalDate.of(2026, 3, 27), 1, FoodTableLayout.EXPECTED, sourceUrl,
                "正誤表67項目中66項目一致。11316の備考は配布表の「油で調理」を保持");
    }

    /**
     * 再試行では必ず新しい起動識別子と取込 ID を使う。
     *
     * @param repository
     *     ジョブ管理情報の保存先
     * @param step
     *     原本取得から公開判定までのステップ
     * @param exportJob
     *     公開成功時に同じプロセスで動かす分析出力ジョブ
     * @param validator
     *     起動識別子と取込元の検証
     * @return 栄養情報取込ジョブ
     */
    @Bean(NUTRITION_IMPORT_JOB_NAME)
    Job nutritionImportBatchJob(JobRepository repository, @Qualifier(NUTRITION_IMPORT_STEP_NAME) Step step,
            @Qualifier(NUTRITION_EXPORT_JOB_NAME) Job exportJob, NutritionImportValidator validator) {
        var export = new StepBuilder("nutritionExportJobStep", repository).job(exportJob)
                .parametersExtractor((job, execution) -> {
                    var result = execution.getJobExecution().getExecutionContext();
                    String id = Long.toString(result.getLong("importId"));
                    return new JobParametersBuilder().addString("run.id", "import-" + id)
                            .addString("importId", id)
                            .addString("publishedVersionId", Long.toString(result.getLong("publishedVersionId")))
                            .addString("targetDate", result.getString("targetDate")).toJobParameters();
                }).build();
        return new JobBuilder(NUTRITION_IMPORT_JOB_NAME, repository).validator(validator).preventRestart()
                .start(step).on("PUBLISHED").to(export)
                .from(step).on("COMPLETED").end()
                .from(step).on("*").fail()
                .end().build();
    }

    /**
     * 解析は原本全体で行い、業務データは取込サービスの独立した取引で確定する。
     *
     * @param repository
     *     ステップ管理情報の保存先
     * @param manager
     *     ステップのトランザクション管理
     * @param tasklet
     *     取込処理
     * @return 取込ステップ
     */
    @Bean(NUTRITION_IMPORT_STEP_NAME)
    Step nutritionImportStep(JobRepository repository, PlatformTransactionManager manager,
            NutritionImportTasklet tasklet) {
        return new StepBuilder(NUTRITION_IMPORT_STEP_NAME, repository).tasklet(tasklet, manager).build();
    }

    /**
     * 起動ランナーが返す取込ジョブの異常をプロセス終了値に反映する。
     *
     * @param event
     *     起動ランナーが受け取った最終実行結果
     * @throws IllegalStateException
     *     取込ジョブが正常終了しなかった場合
     */
    @EventListener
    void verifyImportExit(JobExecutionEvent event) {
        var execution = event.getJobExecution();
        if (NUTRITION_IMPORT_JOB_NAME.equals(execution.getJobInstance().getJobName())
                && execution.getStatus() != BatchStatus.COMPLETED) {
            throw new IllegalStateException("栄養情報取込が異常終了しました。jobExecutionId=" + execution.getId());
        }
    }

    /**
     * 取込を指定したプロセスだけ管理表の同時作成時のロック競合を避ける。公開の排他は業務側で行う。
     *
     * @version 1.0.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(name = "spring.batch.job.name", havingValue = NUTRITION_IMPORT_JOB_NAME)
    @PropertySource("classpath:nutrition-import.properties")
    public static class ImportRepositoryConfig {
    }
}
