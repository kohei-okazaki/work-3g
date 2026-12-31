package jp.co.ha.batch.aihealth;

import static jp.co.ha.batch.base.BatchConfigConst.AI_HEALTH_ANALYSIS_JOB_NAME;

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import jp.co.ha.batch.base.AiHealthJobParametersValidator;
import jp.co.ha.batch.base.BatchConfig;

/**
 * 週間・月間のAI健康分析を単一のジョブとして登録する。
 *
 * @version 1.0.0
 */
@Configuration
public class AiHealthAnalysisConfig extends BatchConfig {

    /**
     * 復旧時は新しい実行IDで業務DBの状態を再照合する。
     *
     * @param repository
     *     ジョブ管理情報の保存先
     * @param validator
     *     分析区分と対象期間の検証
     * @param step
     *     定期分析処理
     * @return 定期分析ジョブ
     */
    @Bean(AI_HEALTH_ANALYSIS_JOB_NAME)
    Job aiHealthAnalysisBatchJob(JobRepository repository, AiHealthJobParametersValidator validator,
            AiHealthAnalysisStep step) {
        return new JobBuilder(AI_HEALTH_ANALYSIS_JOB_NAME, repository)
                .validator(validator)
                .preventRestart()
                .start(step)
                .build();
    }
}
