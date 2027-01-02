package jp.co.ha.batch.base;

import static jp.co.ha.batch.base.BatchConfigConst.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Clock;
import java.util.List;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobInstance;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.batch.autoconfigure.JobExecutionEvent;
import org.springframework.boot.batch.autoconfigure.JobExecutionExitCodeGenerator;
import org.springframework.context.support.GenericApplicationContext;

/**
 * dev の時刻変換、識別パラメータ、終了値を検証する。
 *
 * @version 1.0.0
 */
public class EcsJobRunnerTest {

    /**
     * AI分析では専用の引数検証と業務DBの実行権を使い、通信をまたぐ排他接続を確保しない。
     *
     * @throws Exception
     *     ランナーの起動に失敗した場合
     */
    @Test
    void launchesAnalysisWithoutHoldingNamedLock() throws Exception {
        var source = mock(DataSource.class);
        var operator = mock(JobOperator.class);
        var repository = mock(JobRepository.class);
        var job = mock(Job.class);
        String name = "aiHealthAnalysisBatchJob";
        when(job.getName()).thenReturn(name);
        when(job.getJobParametersValidator()).thenReturn(new AiHealthJobParametersValidator(Clock.systemUTC()));
        var runner = new EcsJobRunner(operator, repository, source, name);
        runner.setJobs(List.of(job));
        var execution = new JobExecution(2L, new JobInstance(1L, name), new JobParameters());
        when(operator.start(eq(job), any(JobParameters.class))).thenReturn(execution);
        String time = "scheduledTime=2024-02-29T22:00:00Z";
        runner.run("analysisType=MONTHLY", time, "run.id=scheduled");
        verify(operator).start(eq(job), argThat((JobParameters params) ->
                "MONTHLY".equals(params.getString("analysisType")) && params.getString("d") == null));
        execution.setStatus(BatchStatus.COMPLETED);
        when(repository.getLastJobExecution(eq(name), any())).thenReturn(execution);
        runner.run("analysisType=MONTHLY", time, "run.id=scheduled");
        runner.run("analysisType=WEEKLY", "d=20240229", "run.id=recovery");
        verify(operator, times(2)).start(eq(job), any(JobParameters.class));
        verifyNoInteractions(source);
    }

    /**
     * JST の予定日を基準とし、UTC の日境界や実行時の端末設定に依存しない。
     *
     * @param time
     *     予定時刻
     * @param day
     *     前日
     * @param month
     *     前月
     * @throws Exception
     *     引数の生成に失敗した場合
     */
    @ParameterizedTest
    @CsvSource({
            "2026-12-31T15:30:00Z,20261231,202612",
            "2026-12-31T18:00:00Z,20261231,202612",
            "2028-02-29T15:30:00Z,20280229,202802",
            "2028-03-01T14:59:59Z,20280229,202802",
            "2028-03-01T15:00:00Z,20280301,202802" })
    void resolvesScheduledPeriod(String time, String day, String month) throws Exception {
        var parameters = new JobParametersBuilder().addString("run.id", "first")
                .addString("scheduledTime", time).toJobParameters();
        var migration = EcsJobRunner.resolve(HEALTH_INFO_MIGRATE_BATCH_JOB_NAME, parameters);
        assertEquals(day, migration.getString("d"));
        assertEquals(month, EcsJobRunner.resolve(MONTHLY_HEALTH_INFO_SUMMARY_BATCH_JOB_NAME, parameters).getString("m"));
        assertEquals(time, migration.getString("scheduledTime"));
        assertFalse(migration.getParameter("run.id").identifying());
        for (var job : new String[] { HEALTH_CHECK_BACTH_JOB_NAME, AWS_SQS_IMPORT_BATCH_JOB_NAME,
                DATA_PURGE_BACTH_JOB_NAME }) {
            var resolved = EcsJobRunner.resolve(job, parameters);
            assertNull(resolved.getString("d"));
            assertEquals(1, resolved.getIdentifyingParameters().size());
            assertTrue(resolved.getParameter("scheduledTime").identifying());
        }
    }

    /**
     * 予定時刻が不正な場合に現在時刻で代用しない。
     *
     * @param value
     *     不正な予定時刻
     */
    @ParameterizedTest
    @ValueSource(strings = { "", "2027-01-01", "2027-02-29T00:30:00Z", "2027-01-01T00:30:00", "invalid" })
    void rejectsInvalidTime(String value) {
        var params = new JobParametersBuilder().addString("run.id", "attempt")
                .addString("scheduledTime", value).toJobParameters();
        assertThrows(InvalidJobParametersException.class, () -> EcsJobRunner.resolve(AWS_SQS_IMPORT_BATCH_JOB_NAME, params));
    }

    /**
     * 手動指定は必須とし、予定時刻との併用を拒否する。
     *
     * @throws Exception
     *     正常な引数が拒否された場合
     */
    @Test
    void checksManualPeriodAndConflicts() throws Exception {
        var manual = new JobParametersBuilder().addString("run.id", "manual");
        var missing = manual.toJobParameters();
        assertThrows(InvalidJobParametersException.class,
                () -> EcsJobRunner.resolve(HEALTH_INFO_MIGRATE_BATCH_JOB_NAME, missing));
        assertThrows(InvalidJobParametersException.class,
                () -> EcsJobRunner.resolve(HEALTH_CHECK_BACTH_JOB_NAME, new JobParameters()));
        var date = manual.addString("d", "20240229").toJobParameters();
        assertEquals(date, EcsJobRunner.resolve(HEALTH_INFO_MIGRATE_BATCH_JOB_NAME, date));
        var month = new JobParametersBuilder(missing).addString("m", "202612").toJobParameters();
        assertEquals(month, EcsJobRunner.resolve(MONTHLY_HEALTH_INFO_SUMMARY_BATCH_JOB_NAME, month));
        var invalid = new JobParametersBuilder(missing).addString("m", "202613").toJobParameters();
        assertThrows(InvalidJobParametersException.class,
                () -> EcsJobRunner.resolve(MONTHLY_HEALTH_INFO_SUMMARY_BATCH_JOB_NAME, invalid));
        var conflict = manual.addString("scheduledTime", "2027-01-01T00:00:00Z").toJobParameters();
        assertThrows(InvalidJobParametersException.class,
                () -> EcsJobRunner.resolve(HEALTH_INFO_MIGRATE_BATCH_JOB_NAME, conflict));
        assertThrows(InvalidJobParametersException.class,
                () -> EcsJobRunner.resolve(HEALTH_INFO_FILE_REGIST_BATCH_JOB_NAME, conflict));
    }

    /**
     * 日次単独の復旧でも、未指定や不正な対象日をサーバーの当日で補わない。
     *
     * @param name
     *     日を指定するジョブ
     * @throws Exception
     *     正しい復旧引数が拒否された場合
     */
    @ParameterizedTest
    @ValueSource(strings = { HEALTH_INFO_MIGRATE_BATCH_JOB_NAME, DAILY_ANALYSIS_JOB_NAME, DAILY_HEALTH_INFO_JOB_NAME,
            DAILY_USER_JOB_NAME, DAILY_API_LOG_JOB_NAME, DAILY_BACTH_LOG_JOB_NAME,
            DAILY_NUTRITION_JOB_NAME })
    void requiresManualDay(String name) throws Exception {
        var manual = new JobParametersBuilder().addString("run.id", "recovery").toJobParameters();
        assertThrows(InvalidJobParametersException.class, () -> EcsJobRunner.resolve(name, manual));
        for (String day : List.of("", "20270229", "20270228Z")) {
            var invalid = new JobParametersBuilder(manual).addString("d", day).toJobParameters();
            assertThrows(InvalidJobParametersException.class, () -> EcsJobRunner.resolve(name, invalid));
        }
        var valid = new JobParametersBuilder(manual).addString("d", "20280229").toJobParameters();
        assertEquals(valid, EcsJobRunner.resolve(name, valid));
    }

    /**
     * 取込は手動・定期ともに対象日を受け付けず、予定時刻は実行識別に残す。
     *
     * @throws Exception
     *     正しい引数が拒否された場合
     */
    @Test
    void importsWithoutTargetDay() throws Exception {
        var manual = new JobParametersBuilder().addString("run.id", "manual").toJobParameters();
        assertEquals(manual, EcsJobRunner.resolve(NUTRITION_IMPORT_JOB_NAME, manual));
        var dated = new JobParametersBuilder(manual).addString("d", "20261222").toJobParameters();
        assertThrows(InvalidJobParametersException.class, () -> EcsJobRunner.resolve(NUTRITION_IMPORT_JOB_NAME, dated));
        var schedule = new JobParametersBuilder().addString("run.id", "scheduled")
                .addString("scheduledTime", "2026-12-22T16:00:00Z").toJobParameters();
        assertEquals(schedule, EcsJobRunner.resolve(NUTRITION_IMPORT_JOB_NAME, schedule));
    }

    /**
     * 日次分析の親ジョブが実行中なら、食品出力を含む各子ジョブの単独再送を開始しない。
     *
     * @param name
     *     単独で再送する子ジョブ名
     * @throws Exception
     *     ロック用の接続を準備できない場合
     */
    @ParameterizedTest
    @ValueSource(strings = { DAILY_HEALTH_INFO_JOB_NAME, DAILY_USER_JOB_NAME, DAILY_API_LOG_JOB_NAME,
            DAILY_BACTH_LOG_JOB_NAME, DAILY_NUTRITION_JOB_NAME })
    void blocksManualRunWhileDailyJobSetHoldsLock(String name) throws Exception {
        var source = mock(DataSource.class);
        var connection = mock(Connection.class);
        var acquire = mock(PreparedStatement.class);
        var result = mock(ResultSet.class);
        when(source.getConnection()).thenReturn(connection);
        when(connection.prepareStatement("SELECT GET_LOCK(?, 0)")).thenReturn(acquire);
        when(acquire.executeQuery()).thenReturn(result);
        when(result.next()).thenReturn(true);
        when(result.getInt(1)).thenReturn(0);
        var operator = mock(JobOperator.class);
        var job = mock(Job.class);
        when(job.getName()).thenReturn(name);
        var runner = new EcsJobRunner(operator, mock(JobRepository.class), source, name);
        runner.setJobs(List.of(job));

        assertThrows(IllegalStateException.class, () -> runner.run("d=20261222", "run.id=resend"));
        verify(acquire).setString(1, "ha-batch:" + DAILY_ANALYSIS_JOB_NAME);
        verify(operator, never()).start(eq(job), any(JobParameters.class));
        verify(connection).close();
    }

    /**
     * 完了済みだけを省略する。失敗からの再実行と起動例外でも解放し、次の起動を妨げない。
     *
     * @param name
     *     起動するジョブ
     * @throws Exception
     *     テスト用接続の準備または起動に失敗した場合
     */
    @ParameterizedTest
    @ValueSource(strings = { HEALTH_CHECK_BACTH_JOB_NAME, AWS_SQS_IMPORT_BATCH_JOB_NAME, DATA_PURGE_BACTH_JOB_NAME,
            NUTRITION_IMPORT_JOB_NAME })
    void releasesLockForEachDelivery(String name) throws Exception {
        var source = mock(DataSource.class);
        var connection = mock(Connection.class);
        var acquire = mock(PreparedStatement.class);
        var release = mock(PreparedStatement.class);
        var result = mock(ResultSet.class);
        when(source.getConnection()).thenReturn(connection);
        when(connection.prepareStatement("SELECT GET_LOCK(?, 0)")).thenReturn(acquire);
        when(connection.prepareStatement("SELECT RELEASE_LOCK(?)")).thenReturn(release);
        when(acquire.executeQuery()).thenReturn(result);
        when(release.executeQuery()).thenReturn(result);
        when(result.next()).thenReturn(true);
        when(result.getInt(1)).thenReturn(1);
        var operator = mock(JobOperator.class);
        var repository = mock(JobRepository.class);
        var job = mock(Job.class);
        when(job.getName()).thenReturn(name);
        var runner = new EcsJobRunner(operator, repository, source, name);
        runner.setJobs(List.of(job));
        var generator = new JobExecutionExitCodeGenerator();
        runner.setApplicationEventPublisher(event -> generator.onApplicationEvent((JobExecutionEvent) event));
        var execution = new JobExecution(2L, new JobInstance(1L, name), new JobParameters());
        execution.setStatus(BatchStatus.FAILED);
        when(repository.getLastJobExecution(eq(name), any())).thenReturn(null, execution);
        when(operator.start(eq(job), any(JobParameters.class)))
                .thenThrow(new IllegalStateException("launch")).thenReturn(execution);
        String time = "scheduledTime=2027-01-01T00:00:00Z";
        boolean nutrition = NUTRITION_IMPORT_JOB_NAME.equals(name);
        String scheduled = "run.id=scheduled";
        assertThrows(IllegalStateException.class, () -> runner.run(time, nutrition ? scheduled : "run.id=a"));
        runner.run(time, nutrition ? scheduled : "run.id=b");
        assertNotEquals(0, generator.getExitCode());
        execution.setStatus(BatchStatus.COMPLETED);
        runner.run(time, nutrition ? scheduled : "run.id=c");
        verify(operator, times(2)).start(eq(job), any(JobParameters.class));
        verify(acquire, times(3)).setString(1, "ha-batch:" + name);
        verify(release, times(3)).setString(1, "ha-batch:" + name);
        verify(release, times(3)).executeQuery();
        verify(connection, times(3)).close();
    }

    /** 異常終了は SpringApplication.exit が取得する終了値にも反映する。 */
    @Test
    void failedJobHasNonZeroExitCode() {
        var execution = new JobExecution(2L, new JobInstance(1L, AWS_SQS_IMPORT_BATCH_JOB_NAME), new JobParameters());
        execution.setStatus(BatchStatus.FAILED);
        try (var context = new GenericApplicationContext()) {
            context.registerBean(JobExecutionExitCodeGenerator.class);
            context.refresh();
            context.publishEvent(new JobExecutionEvent(execution));
            assertNotEquals(0, SpringApplication.exit(context));
        }
    }
}
