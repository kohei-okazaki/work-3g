package jp.co.ha.batch.analysis;

import static jp.co.ha.batch.base.BatchConfigConst.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.configuration.support.MapJobRegistry;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.support.JobOperatorFactoryBean;
import org.springframework.batch.core.repository.support.JdbcJobRepositoryFactoryBean;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.boot.batch.autoconfigure.JobExecutionEvent;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;

import jp.co.ha.batch.base.DailyJobParametersValidator;
import jp.co.ha.common.aws.AwsProperties;
import jp.co.ha.common.system.SystemProperties;

/**
 * ECS 日次分析の実行順、対象日、再配送と子ジョブ異常を外部通信なしで確認する。
 *
 * @version 1.0.0
 */
public class DailyAnalysisJobSetConfigTest {

    /**
     * 途中または最後の子ジョブが失敗したときは親も異常終了する。
     *
     * @param failed
     *     異常終了させるジョブの順番。0 は全件成功
     * @param includeNutrition
     *     食品の専用タスクを使用するか
     * @throws Exception
     *     ジョブの準備または起動に失敗した場合
     */
    @ParameterizedTest
    @CsvSource({ "0,true", "2,true", "5,true", "0,false", "3,false" })
    void runsDailyJobsInOrder(int failed, boolean includeNutrition) throws Exception {
        var db = new EmbeddedDatabaseBuilder().setType(EmbeddedDatabaseType.H2).setName(UUID.randomUUID().toString())
                .addScript("classpath:org/springframework/batch/core/schema-h2.sql").build();
        try {
            var manager = new DataSourceTransactionManager(db);
            var factory = new JdbcJobRepositoryFactoryBean();
            factory.setDataSource(db);
            factory.setTransactionManager(manager);
            factory.afterPropertiesSet();
            var repository = factory.getObject();
            var aws = mock(AwsProperties.class);
            when(aws.backet()).thenReturn("example");
            var validator = new DailyJobParametersValidator(new SystemProperties("10", SystemProperties.Environment.DEV), aws);
            var names = List.of(DAILY_HEALTH_INFO_JOB_NAME, DAILY_USER_JOB_NAME, DAILY_API_LOG_JOB_NAME,
                    DAILY_BACTH_LOG_JOB_NAME, NUTRITION_EXPORT_JOB_NAME);
            var calls = new ArrayList<String>();
            var jobs = new ArrayList<Job>();
            for (String name : names) {
                var step = new StepBuilder(name + "Step", repository).tasklet((contribution, context) -> {
                    var args = context.getStepContext().getStepExecution().getJobExecution().getJobParameters();
                    calls.add(name + ":" + args.getString("d") + ":" + args.getString("run.id"));
                    if (calls.size() == failed) {
                        throw new IllegalStateException("試験用の中断");
                    }
                    return RepeatStatus.FINISHED;
                }, manager).build();
                jobs.add(new JobBuilder(name, repository).validator(validator).start(step).build());
            }
            var config = new DailyAnalysisJobSetConfig();
            var parent = config.dailyAnalysisJobSet(repository, validator,
                    jobs.get(0), jobs.get(1), jobs.get(2), jobs.get(3), jobs.get(4), includeNutrition);
            var registry = new MapJobRegistry();
            registry.register(parent);
            var operatorFactory = new JobOperatorFactoryBean();
            operatorFactory.setJobRepository(repository);
            operatorFactory.setJobRegistry(registry);
            operatorFactory.setTaskExecutor(new SyncTaskExecutor());
            operatorFactory.afterPropertiesSet();
            var operator = operatorFactory.getObject();
            var params = new JobParametersBuilder().addString("run.id", "scheduled")
                    .addString("scheduledTime", "2026-12-22T18:00:00Z").toJobParameters();
            var execution = operator.start(parent, params);
            int count = includeNutrition ? 5 : 4;
            var expected = names.stream().limit(failed == 0 ? count : failed)
                    .map(name -> name + ":20261222:scheduled").toList();
            assertEquals(expected, calls);
            var event = new JobExecutionEvent(execution);
            if (failed == 0) {
                assertEquals(BatchStatus.COMPLETED, execution.getStatus());
                config.verifyDailyExit(event);
            } else {
                assertEquals(BatchStatus.FAILED, execution.getStatus());
                assertThrows(IllegalStateException.class, () -> config.verifyDailyExit(event));
            }
            assertThrows(org.springframework.batch.core.job.JobExecutionException.class,
                    () -> operator.start(parent, params));
            assertEquals(expected, calls);
        } finally {
            db.shutdown();
        }
    }
}
