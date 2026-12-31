package jp.co.ha.batch.analysis;

import static jp.co.ha.batch.base.BatchConfigConst.DAILY_ANALYSIS_JOB_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.DAILY_API_LOG_JOB_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.DAILY_BACTH_LOG_JOB_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.DAILY_HEALTH_INFO_JOB_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.DAILY_NUTRITION_JOB_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.DAILY_USER_JOB_NAME;

import java.time.format.DateTimeFormatter;

import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.batch.autoconfigure.JobExecutionEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;

import jp.co.ha.batch.base.DailyJobParametersValidator;

/**
 * ECS の日次分析で、ローカルの JobSet と同じ順序・対象日で子ジョブを起動する。
 *
 * @version 1.0.0
 */
@Configuration(proxyBeanMethods = false)
public class DailyAnalysisJobSetConfig {

    /**
     * 各ジョブの正常終了後にだけ次のジョブへ進む。
     *
     * @param repository
     *     ジョブ管理情報の保存先
     * @param validator
     *     日付と実行識別子の検証
     * @param health
     *     健康情報
     * @param user
     *     ユーザ情報
     * @param api
     *     API通信ログ
     * @param batch
     *     バッチ実行ログ
     * @param nutrition
     *     食品マスタ4表
     * @param includeNutrition
     *     食品専用の出力権限がある構成では5本目を実行する
     * @return 日次分析の一括起動ジョブ
     */
    @Bean(DAILY_ANALYSIS_JOB_NAME)
    Job dailyAnalysisJobSet(JobRepository repository, DailyJobParametersValidator validator,
            @Qualifier(DAILY_HEALTH_INFO_JOB_NAME) Job health, @Qualifier(DAILY_USER_JOB_NAME) Job user,
            @Qualifier(DAILY_API_LOG_JOB_NAME) Job api, @Qualifier(DAILY_BACTH_LOG_JOB_NAME) Job batch,
            @Qualifier(DAILY_NUTRITION_JOB_NAME) Job nutrition,
            @Value("${ha-batch.daily.include-nutrition:true}") boolean includeNutrition) {
        var builder = new JobBuilder(DAILY_ANALYSIS_JOB_NAME, repository).validator(validator).preventRestart()
                .start(child(repository, health)).next(child(repository, user)).next(child(repository, api))
                .next(child(repository, batch));
        if (includeNutrition) {
            builder.next(child(repository, nutrition));
        }
        return builder.build();
    }

    /**
     * 一括起動と個別シェルの双方でジョブ異常を終了値に反映する。
     *
     * @param event
     *     起動ランナーの最終実行結果
     * @throws IllegalStateException
     *     日次分析に失敗した場合
     */
    @EventListener
    void verifyDailyExit(JobExecutionEvent event) {
        var execution = event.getJobExecution();
        String name = execution.getJobInstance().getJobName();
        switch (name) {
        case DAILY_ANALYSIS_JOB_NAME, DAILY_HEALTH_INFO_JOB_NAME, DAILY_USER_JOB_NAME,
                DAILY_API_LOG_JOB_NAME, DAILY_BACTH_LOG_JOB_NAME, DAILY_NUTRITION_JOB_NAME -> {
            if (execution.getStatus() != BatchStatus.COMPLETED) {
                throw new IllegalStateException(name + " が異常終了しました。jobExecutionId=" + execution.getId());
            }
        }
        default -> {
            // ほかのジョブは対象外。
        }
        }
    }

    /**
     * 同じ予定時刻の再配送で子ジョブの識別子を変えない。
     *
     * @param repository
     *     ステップの保存先
     * @param job
     *     既存の単独ジョブ
     * @return 対象日を渡す起動ステップ
     */
    private Step child(JobRepository repository, Job job) {
        return new StepBuilder(job.getName() + "JobStep", repository).job(job)
                .parametersExtractor((child, execution) -> {
                    var parameters = execution.getJobExecution().getJobParameters();
                    var date = DailyJobParametersValidator.targetDate(parameters);
                    return new JobParametersBuilder().addString("d", date.format(DateTimeFormatter.BASIC_ISO_DATE))
                            .addString("run.id", parameters.getString("run.id")).toJobParameters();
                }).build();
    }
}
