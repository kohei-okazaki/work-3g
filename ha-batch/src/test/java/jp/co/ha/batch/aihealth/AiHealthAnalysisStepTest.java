package jp.co.ha.batch.aihealth;

import static jp.co.ha.batch.base.BatchConfigConst.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobInstance;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.StepExecution;

import jp.co.ha.business.aihealth.service.AiHealthAnalysisService;
import jp.co.ha.business.aihealth.service.AiHealthAnalysisService.Outcome;
import jp.co.ha.business.aihealth.service.AiHealthRecoveryService;
import jp.co.ha.business.aihealth.service.AiHealthScheduleService;
import jp.co.ha.db.dto.AiHealthScheduledCandidate;
import jp.co.ha.db.entity.AiHealthAnalysisJob;

/**
 * 定期分析の逐次実行、終了判定、件数と中断後の再送防止を確認する。
 *
 * @version 1.0.0
 */
public class AiHealthAnalysisStepTest {

    /** 共通の対象基準日 */
    private static final LocalDate BASE = LocalDate.of(2024, 7, 1);
    /** 実行権 */
    private static final AiHealthAnalysisJob JOB = new AiHealthAnalysisJob("WEEKLY", BASE, "r1", 1,
            BASE.atTime(6, 5), 0, "RUNNING");
    /** 本文を含まない成功結果 */
    private static final Outcome SUCCESS = new Outcome(1L, "SUCCESS", null, false, null);
    /** 進捗履歴 */
    private final JobRepository repository = mock(JobRepository.class);
    /** 候補抽出と更新 */
    private final AiHealthScheduleService scheduleService = mock(AiHealthScheduleService.class);
    /** 期限切れの確認 */
    private final AiHealthRecoveryService recoveryService = mock(AiHealthRecoveryService.class);
    /** 共通の分析処理 */
    private final AiHealthAnalysisService analysisService = mock(AiHealthAnalysisService.class);
    /** 検証対象 */
    private final AiHealthAnalysisStep step = new AiHealthAnalysisStep(repository, scheduleService,
            recoveryService, analysisService);
    /** 起動時に生成されるステップ履歴 */
    private StepExecution execution;

    /** 3人分の候補と識別引数を準備する。 */
    @BeforeEach
    void prepare() {
        var parameters = new JobParametersBuilder().addString("analysisType", "WEEKLY").addString("d", "20240630")
                .addString("run.id", "r1").toJobParameters();
        var job = new JobExecution(1L, new JobInstance(1L, AI_HEALTH_ANALYSIS_JOB_NAME), parameters);
        execution = new StepExecution(1L, AI_HEALTH_ANALYSIS_STEP_NAME, job);
        when(scheduleService.acquire("WEEKLY", BASE, "r1")).thenReturn(JOB);
        when(scheduleService.candidates(JOB)).thenReturn(List.of(new AiHealthScheduledCandidate(1, 3),
                new AiHealthScheduledCandidate(2, 3), new AiHealthScheduledCandidate(3, 3)));
    }

    /** 個別失敗・未確定の後も処理し、終了時は失敗とする。 */
    @Test
    void continuesAfterIndividualFailures() {
        when(analysisService.scheduled(anyLong(), eq(JOB))).thenReturn(
                new Outcome(1L, "FAILED", "INVALID_FORMAT", false, null),
                new Outcome(2L, "UNKNOWN", "RESULT_UNKNOWN", false, null), SUCCESS);
        step.doExecute(execution);
        verify(recoveryService).recoverExpired();
        verify(analysisService).scheduled(3, JOB);
        verify(repository, times(3)).updateExecutionContext(execution);
        verify(scheduleService).save(JOB, 3, "FAILED");
        assertEquals(BatchStatus.FAILED, execution.getStatus());
        assertEquals(1, execution.getExecutionContext().getInt("failure"));
        assertEquals(1, execution.getExecutionContext().getInt("unknown"));
        assertEquals(1, execution.getWriteCount());
        assertEquals(0, execution.getExecutionContext().getLong("remaining"));
    }

    /** 手動との競合と再利用には新たな成功を計上しない。 */
    @Test
    void skipsProcessingBusyAndReused() {
        when(analysisService.scheduled(anyLong(), eq(JOB))).thenReturn(
                new Outcome(1L, "PROCESSING", null, false, null), new Outcome(null, "SKIPPED", "BUSY", false, null),
                new Outcome(3L, "SUCCESS", null, true, null));
        step.doExecute(execution);
        assertEquals(3, execution.getFilterCount());
        assertEquals(0, execution.getWriteCount());
        verify(scheduleService).save(JOB, 3, "COMPLETED");
    }

    /**
     * 利用枠の到達時は後続を呼び出さず正常終了する。
     *
     * @param code
     *     日次または月間の上限
     */
    @ParameterizedTest
    @ValueSource(strings = { "DAILY_LIMIT", "MONTHLY_BUDGET" })
    void stopsAtBudget(String code) {
        when(analysisService.scheduled(1, JOB)).thenReturn(new Outcome(null, "SKIPPED", code, false, null));
        step.doExecute(execution);
        verify(analysisService, only()).scheduled(1, JOB);
        assertEquals(ExitStatus.COMPLETED.getExitCode(), execution.getExitStatus().getExitCode());
        assertTrue(execution.getExitStatus().getExitDescription().contains(code));
        assertEquals(2, execution.getExecutionContext().getLong("remaining"));
        verify(scheduleService).save(JOB, 1, "LIMIT");
    }

    /**
     * 設定不備・認証失敗・予約不成立は最初の1件で止める。
     *
     * @param code
     *     全体障害の理由
     */
    @ParameterizedTest
    @ValueSource(strings = { "MODEL_UNAVAILABLE", "INPUT_BOUND_UNKNOWN", "NOT_AUTHORIZED", "RESERVATION_REJECTED" })
    void stopsAtGlobalFailure(String code) {
        when(analysisService.scheduled(1, JOB)).thenReturn(new Outcome(null, "SKIPPED", code, false, null));
        step.doExecute(execution);
        assertEquals(BatchStatus.FAILED, execution.getStatus());
        verify(analysisService, only()).scheduled(1, JOB);
        verify(scheduleService).save(JOB, 1, "FAILED");
    }

    /** 連続した明示拒否で停止する。同一利用者の即時再送は行わない。 */
    @Test
    void stopsAtConsecutiveThrottles() {
        when(analysisService.scheduled(anyLong(), eq(JOB))).thenReturn(
                new Outcome(1L, "FAILED", "COMMUNICATION_FAILED", false, null));
        step.doExecute(execution);
        verify(analysisService).scheduled(1, JOB);
        verify(analysisService).scheduled(2, JOB);
        verifyNoMoreInteractions(analysisService);
        assertTrue(execution.getExitStatus().getExitDescription().contains("THROTTLED"));
        verify(scheduleService).save(JOB, 2, "FAILED");
    }

    /** コミット済みの後で進捗更新に失敗しても再送しない。例外本文を履歴に残さない。 */
    @Test
    void doesNotRepeatAfterProgressFailure() {
        when(analysisService.scheduled(1, JOB)).thenReturn(SUCCESS);
        var fault = new IllegalStateException("private-fixture");
        doThrow(fault).when(repository).updateExecutionContext(execution);
        step.doExecute(execution);
        assertEquals(BatchStatus.FAILED, execution.getStatus());
        assertFalse(execution.getExitStatus().getExitDescription().contains("private-fixture"));
        assertEquals(List.of(fault), execution.getFailureExceptions());
        assertEquals(1, execution.getWriteCount());
        verify(analysisService, only()).scheduled(1, JOB);
        verify(scheduleService).save(JOB, 1, "FAILED");
    }

    /** 停止指示が出た後に後続の利用者を送信しない。 */
    @Test
    void interruptsBetweenCandidates() {
        when(analysisService.scheduled(1, JOB)).thenAnswer(_ -> {
            execution.setTerminateOnly();
            return SUCCESS;
        });
        step.doExecute(execution);
        verify(analysisService, only()).scheduled(1, JOB);
        verify(scheduleService).save(JOB, 1, "FAILED");
        assertEquals(2, execution.getExecutionContext().getLong("remaining"));
    }

    /** 予約を取得できず通信枠が使用中なら、枠が戻ってから同じ本人を受け付ける。 */
    @Test
    void waitsOnlyBeforeTransmission() {
        when(scheduleService.slotBusy()).thenReturn(true);
        when(analysisService.scheduled(1, JOB)).thenReturn(new Outcome(null, "SKIPPED", "RESERVATION_REJECTED", false, null),
                SUCCESS);
        when(analysisService.scheduled(2, JOB)).thenReturn(new Outcome(2L, "UNKNOWN", null, false, null));
        when(analysisService.scheduled(3, JOB)).thenReturn(new Outcome(null, "SKIPPED", "DAILY_LIMIT", false, null));
        step.doExecute(execution);
        verify(analysisService, times(2)).scheduled(1, JOB);
        verify(scheduleService).save(JOB, 3, "FAILED");
        assertEquals(1, execution.getWriteCount());
        assertEquals(1, execution.getExecutionContext().getInt("unknown"));
    }
}
