package jp.co.ha.batch.base;

import static jp.co.ha.batch.base.BatchConfigConst.AI_HEALTH_ANALYSIS_JOB_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.AWS_SQS_IMPORT_BATCH_JOB_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.DAILY_ANALYSIS_JOB_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.DAILY_API_LOG_JOB_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.DAILY_BACTH_LOG_JOB_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.DAILY_HEALTH_INFO_JOB_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.DAILY_NUTRITION_JOB_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.DAILY_USER_JOB_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.DATA_PURGE_BACTH_JOB_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.HEALTH_CHECK_BACTH_JOB_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.HEALTH_INFO_MIGRATE_BATCH_JOB_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.MONTHLY_HEALTH_INFO_SUMMARY_BATCH_JOB_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.NUTRITION_IMPORT_JOB_NAME;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import javax.sql.DataSource;

import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobExecutionAlreadyRunningException;
import org.springframework.batch.core.launch.JobInstanceAlreadyCompleteException;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.launch.JobRestartException;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.batch.autoconfigure.JobLauncherApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.system.SystemProperties.Environment;

/**
 * dev の単発タスクでジョブ別の排他方式を選び、Boot の同期起動処理に渡す。
 *
 * @version 1.0.0
 */
@Component
@Profile("dev")
@ConditionalOnBooleanProperty(name = "spring.batch.job.enabled", matchIfMissing = true)
public class EcsJobRunner extends JobLauncherApplicationRunner {

    /** 予定時刻と実行結果を紐付ける運用ログ */
    private static final Logger logger = LoggerFactory.getLogger(EcsJobRunner.class);
    /** 手動で指定する日付はオフセットを付けず、暦上の存在を確認する */
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("uuuuMMdd")
            .withResolverStyle(ResolverStyle.STRICT);
    /** 月次集計に渡す年月 */
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("uuuuMM");
    /** タスク間で共有する実行履歴 */
    private final JobRepository repository;
    /** ステップの取引とは別のセッションでロックを保持する接続元 */
    private final DataSource dataSource;

    /**
     * 実行対象を Boot の標準起動引数から選択する。
     *
     * @param operator
     *     同期ジョブ起動元
     * @param repository
     *     実行履歴
     * @param dataSource
     *     共用 MySQL
     * @param name
     *     起動するジョブ名
     */
    EcsJobRunner(JobOperator operator, JobRepository repository, DataSource dataSource,
            @Value("${spring.batch.job.name}") String name) {
        super(operator);
        this.repository = repository;
        this.dataSource = dataSource;
        setJobName(name);
    }

    @Override
    protected void execute(Job job, JobParameters parameters) throws JobExecutionAlreadyRunningException,
            JobRestartException, JobInstanceAlreadyCompleteException, InvalidJobParametersException {
        String name = job.getName();
        if (AI_HEALTH_ANALYSIS_JOB_NAME.equals(name)) {
            // 週月・基準日別の業務DBの所有権を使い、通信中に名前付きロック用の接続を残さない。
            job.getJobParametersValidator().validate(parameters);
            launchUnlessCompleted(job, parameters);
            return;
        }
        var resolved = resolve(name, parameters);
        // 子ジョブ単独の手動再送も親の実行中は開始しない。
        String lock = "ha-batch:" + switch (name) {
        case DAILY_HEALTH_INFO_JOB_NAME, DAILY_USER_JOB_NAME, DAILY_API_LOG_JOB_NAME,
                DAILY_BACTH_LOG_JOB_NAME, DAILY_NUTRITION_JOB_NAME -> DAILY_ANALYSIS_JOB_NAME;
        default -> name;
        };
        try (var connection = dataSource.getConnection()) {
            checkLock(connection, "SELECT GET_LOCK(?, 0)", lock);
            try {
                launchUnlessCompleted(job, resolved);
            } finally {
                checkLock(connection, "SELECT RELEASE_LOCK(?)", lock);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("バッチの排他制御に失敗しました。job=" + name, e);
        }
    }

    /**
     * 定期起動ではジョブ名と予定時刻で同一性を判定し、配送ごとの ID は履歴にだけ残す。
     *
     * @param name
     *     Spring Batch のジョブ名
     * @param parameters
     *     コンテナからの起動引数
     * @return 既存の Reader・Writer に渡す引数
     * @throws InvalidJobParametersException
     *     必須値の不足、日時の誤り、手動指定との競合がある場合
     */
    static JobParameters resolve(String name, JobParameters parameters) throws InvalidJobParametersException {
        if (NUTRITION_IMPORT_JOB_NAME.equals(name)) {
            NutritionImportJobParametersValidator.validateLaunch(parameters, Environment.DEV);
            return parameters;
        }
        String runId = parameters.getString("run.id");
        if (runId == null || !runId.matches("[a-zA-Z0-9._-]{1,128}")) {
            throw new InvalidJobParametersException("実行 ID が不正です");
        }
        String time = parameters.getString("scheduledTime");
        String day = parameters.getString("d");
        String month = parameters.getString("m");
        try {
            if (time == null) {
                validateManual(name, day, month, runId);
                return parameters;
            }
            if (day != null || month != null || parameters.parameters().size() != 2) {
                throw new InvalidJobParametersException("予定時刻と手動引数は併用できません");
            }
            var date = DailyJobParametersValidator.scheduledDate(time);
            var builder = new JobParametersBuilder().addString("scheduledTime", time).addString("run.id", runId, false);
            return switch (name) {
            case HEALTH_INFO_MIGRATE_BATCH_JOB_NAME -> builder
                    .addString("d", date.minusDays(1).format(DateTimeFormatter.BASIC_ISO_DATE), false).toJobParameters();
            case MONTHLY_HEALTH_INFO_SUMMARY_BATCH_JOB_NAME -> builder
                    .addString("m", date.minusMonths(1).format(MONTH), false).toJobParameters();
            case HEALTH_CHECK_BACTH_JOB_NAME, AWS_SQS_IMPORT_BATCH_JOB_NAME,
                    DATA_PURGE_BACTH_JOB_NAME -> builder.toJobParameters();
            case DAILY_ANALYSIS_JOB_NAME -> parameters;
            default -> throw new InvalidJobParametersException("定期起動の対象外です");
            };
        } catch (DateTimeException _) {
            throw new InvalidJobParametersException("対象期間または予定時刻が不正です");
        }
    }

    /**
     * 再送時に対象期間の省略や取違えで別の日の出力を更新しないようにする。
     *
     * @param name
     *     ジョブ名
     * @param day
     *     日の指定
     * @param month
     *     月の指定
     * @param runId
     *     手動の実行 ID
     * @throws InvalidJobParametersException
     *     期間や実行 ID が起動方法と一致しない場合
     */
    private static void validateManual(String name, String day, String month, String runId)
            throws InvalidJobParametersException {
        boolean needsDay = switch (name) {
        case HEALTH_INFO_MIGRATE_BATCH_JOB_NAME, DAILY_ANALYSIS_JOB_NAME, DAILY_HEALTH_INFO_JOB_NAME,
                DAILY_USER_JOB_NAME, DAILY_API_LOG_JOB_NAME, DAILY_BACTH_LOG_JOB_NAME,
                DAILY_NUTRITION_JOB_NAME -> true;
        default -> false;
        };
        if ("scheduled".equals(runId) || needsDay != (day != null)
                || MONTHLY_HEALTH_INFO_SUMMARY_BATCH_JOB_NAME.equals(name) != (month != null)) {
            throw new InvalidJobParametersException("手動起動の対象期間または実行 ID が不正です");
        }
        if (day != null) {
            LocalDate.parse(day, DAY);
        }
        if (month != null) {
            YearMonth.parse(month, MONTH);
        }
    }

    /**
     * 同一セッションで取得・解放の成功を確認する。競合時は待機せず異常終了する。
     *
     * @param connection
     *     ロック専用接続
     * @param sql
     *     取得または解放の固定 SQL
     * @param lock
     *     ジョブ単位のロック名
     * @throws SQLException
     *     DB 障害またはロックの取得・解放失敗
     */
    private static void checkLock(Connection connection, String sql, String lock) throws SQLException {
        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, lock);
            try (var result = statement.executeQuery()) {
                if (!result.next() || result.getInt(1) != 1) {
                    throw new SQLException("ロック競合またはセッション異常 " + lock);
                }
            }
        }
    }

    /**
     * 同一予定で完了した実行だけを配送済みとして扱う。
     *
     * @param job
     *     起動対象
     * @param parameters
     *     識別条件を含むジョブ引数
     * @throws JobExecutionAlreadyRunningException
     *     同一ジョブの実行中
     * @throws JobRestartException
     *     再開不可の場合
     * @throws JobInstanceAlreadyCompleteException
     *     同一ジョブが完了済みの場合
     * @throws InvalidJobParametersException
     *     起動引数が不正な場合
     */
    private void launchUnlessCompleted(Job job, JobParameters parameters) throws JobExecutionAlreadyRunningException,
            JobRestartException, JobInstanceAlreadyCompleteException, InvalidJobParametersException {
        if (parameters.getString("scheduledTime") != null) {
            var previous = repository.getLastJobExecution(job.getName(), parameters);
            if (previous != null && previous.getStatus() == BatchStatus.COMPLETED) {
                logger.info("配送済みのため起動を省略 job=" + job.getName() + " id=" + previous.getId());
                return;
            }
        }
        launch(job, parameters);
    }

    /**
     * 長時間実行をログ監視に通知し、実行中の取引は中断しない。
     *
     * @param job
     *     起動対象
     * @param parameters
     *     対象期間を確定した引数
     * @throws JobExecutionAlreadyRunningException
     *     同じ処理を実行中の場合
     * @throws JobRestartException
     *     再開できない場合
     * @throws JobInstanceAlreadyCompleteException
     *     同じ識別子で完了している場合
     * @throws InvalidJobParametersException
     *     業務引数が不正な場合
     */
    private void launch(Job job, JobParameters parameters) throws JobExecutionAlreadyRunningException,
            JobRestartException, JobInstanceAlreadyCompleteException, InvalidJobParametersException {
        int minutes = switch (job.getName()) {
        case HEALTH_CHECK_BACTH_JOB_NAME -> 4;
        case AWS_SQS_IMPORT_BATCH_JOB_NAME -> 14;
        default -> 60;
        };
        String details = "env=dev job=" + job.getName() + " scheduledTime=" + parameters.getString("scheduledTime")
                + " run.id=" + parameters.getString("run.id") + " d=" + parameters.getString("d")
                + " m=" + parameters.getString("m");
        logger.info("起動 " + details);
        try (var timer = Executors.newSingleThreadScheduledExecutor()) {
            var warning = timer.schedule(() -> logger.warn("BATCH_RUNTIME_EXCEEDED " + details), minutes, TimeUnit.MINUTES);
            try {
                super.execute(job, parameters);
            } finally {
                warning.cancel(false);
            }
        }
    }
}
