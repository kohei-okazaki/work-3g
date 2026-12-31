package jp.co.ha.batch.aihealth;

import static jp.co.ha.batch.base.BatchConfigConst.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicInteger;

import javax.sql.DataSource;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.zaxxer.hikari.HikariDataSource;

import jp.co.ha.batch.Application;
import jp.co.ha.business.aihealth.service.AiHealthConsentService;
import jp.co.ha.common.aws.BedrockClient;
import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.exception.SystemException;

/**
 * 専用MySQLとlocalのスタブで定期ジョブの実行権、取引、処理件数と復旧を確認する。
 *
 * @version 1.0.0
 */
@Tag("integration")
@ActiveProfiles("local")
@SpringBootTest(classes = Application.class, webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.batch.job.enabled=false", "spring.batch.job.name=aiHealthAnalysisBatchJob", "spring.flyway.enabled=true",
        "spring.datasource.url=jdbc:tc:mysql:9.7.4.1-work3g.1:///ai_health_jobs",
        "spring.datasource.driver-class-name=org.testcontainers.jdbc.ContainerDatabaseDriver",
        "spring.datasource.username=", "spring.datasource.password=", "spring.datasource.hikari.minimum-idle=1",
        "aws.bedrock.enabled=true", "aws.bedrock.stubflag=true", "ai-health.usage.batch-limit=2" })
public class AiHealthAnalysisJobMySqlTest {

    /** 実ジョブの起動元 */
    @Autowired
    private JobOperator operator;
    /** 週月共通の登録済みジョブ */
    @Autowired
    @Qualifier(AI_HEALTH_ANALYSIS_JOB_NAME)
    private Job job;
    /** テスト対象の接続プール */
    @Autowired
    private DataSource source;
    /** 専用DBでのデータ作成と保存結果の確認 */
    @Autowired
    private JdbcTemplate jdbc;
    /** 本人の同意と定期設定 */
    @Autowired
    private AiHealthConsentService consentService;
    /** 実通信を行わないスタブ */
    @MockitoSpyBean
    private BedrockClient client;

    /**
     * 候補なし・対象外、週月重複、上限超過後の再実行と接続返却を検証する。
     *
     * @throws Exception
     *     実行やスタブの検査に失敗した場合
     */
    @Test
    void fixesPeriodReusesResultsAndReleasesConnections() throws Exception {
        var end = LocalDate.of(2024, 2, 29);
        assertTrue(client.stub());
        assertEquals(0, run("WEEKLY", "d", "20240229", "empty", BatchStatus.COMPLETED).getReadCount());
        for (long id = 101; id <= 108; id++) {
            register(id, id == 107 ? end.plusDays(1) : end);
            if (id != 104) {
                consentService.agree(id, "v1", 0);
                if (id != 105) {
                    consentService.changeSchedule(id, 1, 1, true);
                }
            }
        }
        consentService.stop(106, 1);
        jdbc.update("UPDATE DASHBOARD_USER_INFO SET DELETE_FLAG = TRUE WHERE SEQ_USER_ID = 108");
        var calls = new AtomicInteger();
        doAnswer(invocation -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            assertTrue(TransactionSynchronizationManager.getResourceMap().isEmpty());
            assertEquals(0, source.unwrap(HikariDataSource.class).getHikariPoolMXBean().getActiveConnections());
            calls.incrementAndGet();
            return invocation.callRealMethod();
        }).when(client).converse(any());

        var first = run("WEEKLY", "d", "20240229", "week", BatchStatus.COMPLETED);
        assertEquals(2, first.getWriteCount());
        assertEquals(1, first.getExecutionContext().getLong("remaining"));
        assertEquals("LIMIT", status("WEEKLY", end));
        var next = run("WEEKLY", "d", "20240229", "retry", BatchStatus.COMPLETED);
        assertEquals(1, next.getWriteCount());
        assertEquals(1, next.getFilterCount());
        assertEquals(3, calls.get());
        assertEquals(3, jdbc.queryForObject("""
                SELECT COUNT(*) FROM AI_HEALTH_ANALYSIS WHERE PERIOD_TYPE = 'WEEKLY' AND STATUS = 'SUCCESS'
                AND SEQ_USER_ID BETWEEN 101 AND 103 AND START_DATE = '2024-02-23' AND END_DATE = '2024-02-29'
                """, Integer.class));
        var monthly = run("MONTHLY", "scheduledTime", "2024-02-29T22:00:00Z", "scheduled", BatchStatus.COMPLETED);
        assertEquals(2, monthly.getWriteCount());
        assertEquals(5, calls.get());
        assertEquals(2, jdbc.queryForObject("""
                SELECT COUNT(*) FROM AI_HEALTH_ANALYSIS WHERE PERIOD_TYPE = 'MONTHLY' AND STATUS = 'SUCCESS'
                AND START_DATE = '2024-01-31' AND END_DATE = '2024-02-29'
                """, Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM AI_HEALTH_ANALYSIS_USAGE", Integer.class));
    }

    /**
     * 全体障害で停止し、次の実行は未課金の拒否を再受付する。失効前の横取りは禁止する。
     *
     * @throws Exception
     *     ジョブの起動に失敗した場合
     */
    @Test
    void resumesExpiredOwnershipAndRetriesOnlyRejectedRequests() throws Exception {
        var end = LocalDate.of(2024, 6, 30);
        for (long id = 201; id <= 202; id++) {
            register(id, end);
            consentService.agree(id, "v1", 0);
            consentService.changeSchedule(id, 1, 1, true);
        }
        jdbc.update("""
                INSERT INTO AI_HEALTH_ANALYSIS_JOB (PERIOD_TYPE, BASE_DATE, RUN_ID, LEASE_UNTIL)
                VALUES ('WEEKLY', '2024-07-01', 'owner', '2099-01-01')
                """);
        run("WEEKLY", "d", "20240630", "conflict", BatchStatus.FAILED);
        verify(client, never()).converse(any());
        assertEquals("RUNNING", status("WEEKLY", end));
        jdbc.update("UPDATE AI_HEALTH_ANALYSIS_JOB SET LEASE_UNTIL = '2024-07-01' WHERE RUN_ID = 'owner'");
        doThrow(new SystemException(CommonErrorCode.AWS_BEDROCK_CONFIGURATION_ERROR, "fixture"))
                .doCallRealMethod().when(client).converse(any());
        var failed = run("WEEKLY", "d", "20240630", "recover", BatchStatus.FAILED);
        assertEquals(1, failed.getExecutionContext().getInt("failure"));
        assertEquals(1, failed.getExecutionContext().getLong("remaining"));
        assertEquals("FAILED", status("WEEKLY", end));
        assertEquals(2, run("WEEKLY", "d", "20240630", "fixed", BatchStatus.COMPLETED).getWriteCount());
        assertEquals("COMPLETED", status("WEEKLY", end));
        verify(client, times(3)).converse(any());
        assertEquals(2, jdbc.queryForObject("""
                SELECT PROCESSED_COUNT FROM AI_HEALTH_ANALYSIS_JOB
                WHERE RUN_ID = 'fixed' AND GENERATION = 3 AND LEASE_UNTIL IS NULL
                """, Integer.class));
    }

    /**
     * 結果不明のときは後続を継続し、別の実行IDで再開しても成功・未確定の両方を再送しない。
     *
     * @throws Exception
     *     ジョブの起動に失敗した場合
     */
    @Test
    void finishesOtherCandidatesAndDoesNotResendUnknown() throws Exception {
        for (long id = 401; id <= 402; id++) {
            register(id, LocalDate.of(2024, 12, 31));
            consentService.agree(id, "v1", 0);
            consentService.changeSchedule(id, 1, 1, true);
        }
        doThrow(new SystemException(CommonErrorCode.AWS_BEDROCK_RESULT_UNKNOWN, "fixture"))
                .doCallRealMethod().when(client).converse(any());
        var first = run("MONTHLY", "d", "20241231", "partial", BatchStatus.FAILED);
        assertEquals(1, first.getExecutionContext().getInt("unknown"));
        assertEquals(1, first.getWriteCount());
        var next = run("MONTHLY", "d", "20241231", "check", BatchStatus.FAILED);
        assertEquals(1, next.getExecutionContext().getInt("unknown"));
        assertEquals(1, next.getFilterCount());
        verify(client, times(2)).converse(any());
    }

    /**
     * 候補を抽出した後に定期設定が無効化された本人を送信対象から外す。
     *
     * @throws Exception
     *     起動または設定更新に失敗した場合
     */
    @Test
    void checksConsentAfterSelection() throws Exception {
        var end = LocalDate.of(2024, 9, 30);
        for (long id = 301; id <= 302; id++) {
            register(id, end);
            consentService.agree(id, "v1", 0);
            consentService.changeSchedule(id, 1, 1, true);
        }
        doAnswer(invocation -> {
            consentService.changeSchedule(302, 1, 2, false);
            return invocation.callRealMethod();
        }).when(client).converse(any());
        var step = run("WEEKLY", "d", "20240930", "withdraw", BatchStatus.COMPLETED);
        assertEquals(1, step.getWriteCount());
        assertEquals(1, step.getFilterCount());
        verify(client, times(1)).converse(any());
    }

    /**
     * 架空の本人と1日の測定値だけを登録する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param day
     *     測定日
     */
    private void register(long seqUserId, LocalDate day) {
        jdbc.update("""
                INSERT INTO DASHBOARD_USER_INFO (SEQ_USER_ID, PASSWORD, MAIL_ADDRESS, PASSWORD_EXPIRE,
                    REG_DATE, UPDATE_DATE) VALUES (?, 'fixture', ?, '2099-01-01', NOW(), NOW())
                """, seqUserId, seqUserId + "@example.invalid");
        jdbc.update("""
                INSERT INTO HEALTH_INFO (SEQ_USER_ID, HEIGHT, WEIGHT, BMI, STANDARD_WEIGHT, HEALTH_INFO_REG_DATE,
                    SEQ_BMI_RANGE_MT_ID, REG_DATE, UPDATE_DATE, WAIST_CIRCUMFERENCE)
                VALUES (?, 170, 62, 21, 64, ?, 1, NOW(), NOW(), 75)
                """, seqUserId, day.atTime(23, 59));
    }

    /**
     * 週月と基準日を指定して業務側の状態を確認する。
     *
     * @param type
     *     分析区分
     * @param end
     *     対象末日
     * @return 実行状態
     */
    private String status(String type, LocalDate end) {
        return jdbc.queryForObject("SELECT STATUS FROM AI_HEALTH_ANALYSIS_JOB WHERE PERIOD_TYPE = ? AND BASE_DATE = ?",
                String.class, type, end.plusDays(1));
    }

    /**
     * ジョブを起動し、Spring Batch の実行履歴と終了結果の一致を確認する。
     *
     * @param type
     *     分析区分
     * @param key
     *     終了日または予定時刻の引数名
     * @param value
     *     日時の値
     * @param runId
     *     実行識別子
     * @param expected
     *     期待する終了状態
     * @return 集計を持つステップ実行
     * @throws Exception
     *     ジョブの起動に失敗した場合
     */
    private StepExecution run(String type, String key, String value, String runId, BatchStatus expected) throws Exception {
        var parameters = new JobParametersBuilder().addString("analysisType", type)
                .addString(key, value).addString("run.id", runId).toJobParameters();
        var execution = operator.start(job, parameters);
        var step = execution.getStepExecutions().iterator().next();
        assertEquals(expected, execution.getStatus(), step.getExitStatus().getExitDescription());
        assertEquals(expected.name(), jdbc.queryForObject(
                "SELECT STATUS FROM BATCH_JOB_EXECUTION WHERE JOB_EXECUTION_ID = ?", String.class, execution.getId()));
        return step;
    }
}
