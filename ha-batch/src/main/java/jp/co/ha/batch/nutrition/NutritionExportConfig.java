package jp.co.ha.batch.nutrition;

import static jp.co.ha.batch.base.BatchConfigConst.NUTRITION_EXPORT_JOB_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.NUTRITION_EXPORT_STEP_NAME;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Set;

import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.batch.autoconfigure.JobExecutionEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.transaction.PlatformTransactionManager;

import jp.co.ha.batch.base.BatchConfig;

/**
 * 食品マスタの分析連携ジョブを構成する。
 *
 * @version 1.0.0
 */
@Configuration
public class NutritionExportConfig extends BatchConfig {

    /** 任意の保存先や対象表を引数で指定させない */
    private static final Set<String> KEYS = Set.of("run.id", "importId", "publishedVersionId", "targetDate");

    /**
     * 再送ごとに別の実行 ID を使い、同じ取込から照合し直す。
     *
     * @param repository
     *     ジョブ管理情報の保存先
     * @param step
     *     分析連携ステップ
     * @return 栄養情報ファイル連携ジョブ
     */
    @Bean(NUTRITION_EXPORT_JOB_NAME)
    Job nutritionExportBatchJob(JobRepository repository, @Qualifier(NUTRITION_EXPORT_STEP_NAME) Step step) {
        return new JobBuilder(NUTRITION_EXPORT_JOB_NAME, repository)
                .validator(this::validate).preventRestart().start(step).build();
    }

    /**
     * 照会から4表の転送・照合まで配置日ごとの排他を維持する。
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
        return new StepBuilder(NUTRITION_EXPORT_STEP_NAME, repository).tasklet(tasklet, manager).build();
    }

    /**
     * 自動起動の版と配置日は必ず対で指定し、再送では取込 ID だけを指定する。
     *
     * @param parameters
     *     起動引数
     * @throws InvalidJobParametersException
     *     形式または組み合わせが不正な場合
     */
    void validate(JobParameters parameters) throws InvalidJobParametersException {
        for (var p : parameters) {
            if (!KEYS.contains(p.name()) || !(p.value() instanceof String) || !p.identifying()) {
                throw new InvalidJobParametersException("栄養情報出力の識別パラメータが不正です");
            }
        }
        String date = parameters.getString("targetDate");
        String version = parameters.getString("publishedVersionId");
        String runId = parameters.getString("run.id");
        String id = parameters.getString("importId");
        try {
            if (runId == null || !runId.matches("[a-zA-Z0-9._-]{1,128}")
                    || id == null || !id.matches("[1-9][0-9]{0,18}") || (date == null) != (version == null)
                    || date != null && (!date.matches("[1-9][0-9]{7}") || !version.matches("[1-9][0-9]{0,18}"))) {
                throw new InvalidJobParametersException("実行ID、取込ID、版IDまたは配置日が不正です");
            }
            Long.parseLong(id);
            if (date != null) {
                LocalDate.parse(date, DateTimeFormatter.BASIC_ISO_DATE);
                Long.parseLong(version);
            }
        } catch (NumberFormatException | DateTimeParseException e) {
            throw new InvalidJobParametersException("取込ID、版IDまたは配置日が範囲外です");
        }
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
