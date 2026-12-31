package jp.co.ha.business.aihealth.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import jp.co.ha.db.dto.AiHealthScheduledCandidate;
import jp.co.ha.db.entity.AiHealthAnalysisJob;
import jp.co.ha.db.entity.AiHealthAnalysisSlot;
import jp.co.ha.db.mapper.AiHealthAnalysisConsentMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisJobMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisSlotMapper;

/**
 * 定期実行の世代、処理枠の二重計上防止と候補の取得上限を確認する。
 *
 * @version 1.0.0
 */
public class AiHealthScheduleServiceTest {

    /** 週月の重なる基準日 */
    private static final LocalDate BASE = LocalDate.of(2024, 7, 1);
    /** 所有期限の起点 */
    private static final LocalDateTime NOW = BASE.atTime(6, 0);
    /** 初期の通信上限35秒と余裕時間 */
    private static final LocalDateTime UNTIL = NOW.plusSeconds(155);
    /** 初回の所有権 */
    private static final AiHealthAnalysisJob JOB = new AiHealthAnalysisJob("WEEKLY", BASE, "a", 1, UNTIL, 0, "RUNNING");
    /** 進捗の保存先 */
    private final AiHealthAnalysisJobMapper jobs = mock(AiHealthAnalysisJobMapper.class);
    /** 候補の抽出先 */
    private final AiHealthAnalysisConsentMapper consents = mock(AiHealthAnalysisConsentMapper.class);
    /** 通信枠の照会先 */
    private final AiHealthAnalysisSlotMapper slots = mock(AiHealthAnalysisSlotMapper.class);
    /** 処理人数と文面の設定 */
    private final MockEnvironment environment = new MockEnvironment().withProperty("ai-health.consent-version", "v1")
            .withProperty("ai-health.usage.batch-limit", "1000");
    /** 定期実行サービス */
    private final AiHealthScheduleService scheduleService = new AiHealthScheduleService(jobs, consents, slots, environment,
            Clock.fixed(NOW.atZone(ZoneId.of("Asia/Tokyo")).toInstant(), ZoneId.of("Asia/Tokyo")));

    /** 取得・競合・世代交代と予約後の処理人数を照合する。 */
    @Test
    void fencesProgressAndUsesAbsoluteCounts() {
        var resumed = new AiHealthAnalysisJob("WEEKLY", BASE, "b", 2, UNTIL, 0, "RUNNING");
        when(jobs.lock("WEEKLY", BASE)).thenReturn(null, JOB, JOB, JOB, resumed);
        when(jobs.insert("WEEKLY", BASE, "a", UNTIL)).thenReturn(1);
        assertEquals(JOB, scheduleService.acquire("WEEKLY", BASE, "a"));
        when(jobs.resume("WEEKLY", BASE, "b", 1, NOW, UNTIL)).thenReturn(0, 1);
        assertThrows(IllegalStateException.class, () -> scheduleService.acquire("WEEKLY", BASE, "b"));
        assertEquals(resumed, scheduleService.acquire("WEEKLY", BASE, "b"));
        var claimed = new AiHealthAnalysisJob("WEEKLY", BASE, "b", 2, UNTIL, 1, "RUNNING");
        when(jobs.lock("WEEKLY", BASE)).thenReturn(claimed);
        when(jobs.saveProgress(claimed, NOW)).thenReturn(1);
        scheduleService.save(resumed, 1, "RUNNING");
        verify(jobs).saveProgress(claimed, NOW);
        var released = new AiHealthAnalysisJob("WEEKLY", BASE, "b", 2, null, 2, "COMPLETED");
        when(jobs.saveProgress(released, NOW)).thenReturn(1);
        scheduleService.save(resumed, 2, "COMPLETED");
        assertThrows(IllegalStateException.class, () -> scheduleService.save(JOB, 2, "FAILED"));
    }

    /** 日付の半開区間と取得上限を固定し、設定不備の際は検索しない。 */
    @Test
    void fixesCandidateWindowAndLimit() {
        var list = List.of(new AiHealthScheduledCandidate(7, 120));
        when(consents.findScheduled("v1", BASE.minusDays(7).atStartOfDay(), BASE.atStartOfDay(), "WEEKLY", 100))
                .thenReturn(list);
        assertEquals(list, scheduleService.candidates(JOB));
        environment.setProperty("ai-health.usage.batch-limit", "0");
        assertThrows(IllegalStateException.class, () -> scheduleService.candidates(JOB));
        environment.setProperty("ai-health.usage.batch-limit", "1");
        environment.setProperty("ai-health.consent-version", "");
        assertThrows(IllegalStateException.class, () -> scheduleService.candidates(JOB));
        verify(consents, only()).findScheduled(anyString(), any(), any(), anyString(), eq(100));
    }

    /** 通信枠の欠落、未使用、期限到達と競合を区別する。 */
    @Test
    void waitsOnlyForActiveLease() {
        when(slots.lock(1)).thenReturn(null, new AiHealthAnalysisSlot(1, null, null, 0, null),
                new AiHealthAnalysisSlot(1, 1L, 1, 1, NOW), new AiHealthAnalysisSlot(1, 1L, 1, 1, UNTIL));
        assertFalse(scheduleService.slotBusy());
        assertFalse(scheduleService.slotBusy());
        assertFalse(scheduleService.slotBusy());
        assertTrue(scheduleService.slotBusy());
    }
}
