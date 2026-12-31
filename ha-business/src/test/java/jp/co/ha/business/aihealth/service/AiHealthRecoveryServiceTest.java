package jp.co.ha.business.aihealth.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import jp.co.ha.db.condition.AiHealthAttempt;
import jp.co.ha.db.dto.AiHealthAnalysisState;
import jp.co.ha.db.entity.AiHealthAnalysisConsent;
import jp.co.ha.db.entity.AiHealthAnalysisUsage;
import jp.co.ha.db.mapper.AiHealthAnalysisConsentMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisDayMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisJobMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisMonthMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisSlotMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisUsageMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisUserDayMapper;
import jp.co.ha.db.mapper.DashboardUserInfoMapper;

/**
 * 中断後の再読取、手動照合、保持期限と退会処理を検証する。
 *
 * @version 1.0.0
 */
public class AiHealthRecoveryServiceTest {

    /** 閏年の2月末から90日が過ぎた時点 */
    private static final LocalDateTime NOW = LocalDateTime.of(2024, 5, 30, 0, 0);
    /** 日本時間の判定時計 */
    private static final Clock CLOCK = Clock.fixed(NOW.atZone(ZoneId.of("Asia/Tokyo")).toInstant(), ZoneId.of("Asia/Tokyo"));
    /** 復旧対象 */
    private static final AiHealthAttempt ATTEMPT = new AiHealthAttempt(7, 88, 3);
    /** 保持期間の初期値 */
    private static final AiHealthRetention SETTINGS = new AiHealthRetention(90, 30, 90, 13);
    /** 本人 */
    private final DashboardUserInfoMapper users = mock(DashboardUserInfoMapper.class);
    /** 同意 */
    private final AiHealthAnalysisConsentMapper consents = mock(AiHealthAnalysisConsentMapper.class);
    /** 分析本体 */
    private final AiHealthAnalysisMapper analyses = mock(AiHealthAnalysisMapper.class);
    /** 課金明細 */
    private final AiHealthAnalysisUsageMapper usage = mock(AiHealthAnalysisUsageMapper.class);
    /** 明細の状態 */
    private final AiHealthAnalysisUsage row = mock(AiHealthAnalysisUsage.class);
    /** 料金管理 */
    private final AiHealthSettlementService settlementService = mock(AiHealthSettlementService.class);
    /** 通信枠 */
    private final AiHealthAnalysisSlotMapper slots = mock(AiHealthAnalysisSlotMapper.class);
    /** 日次枠 */
    private final AiHealthAnalysisDayMapper days = mock(AiHealthAnalysisDayMapper.class);
    /** 手動分析の本人日 */
    private final AiHealthAnalysisUserDayMapper userDays = mock(AiHealthAnalysisUserDayMapper.class);
    /** 匿名の月次集計 */
    private final AiHealthAnalysisMonthMapper months = mock(AiHealthAnalysisMonthMapper.class);
    /** 定期進捗 */
    private final AiHealthAnalysisJobMapper jobs = mock(AiHealthAnalysisJobMapper.class);
    /** 復旧 */
    private final AiHealthRecoveryService recoveryService = new AiHealthRecoveryService(users, analyses, usage,
            settlementService, slots, SETTINGS, CLOCK);
    /** 保持管理 */
    private final AiHealthRetentionService retentionService = new AiHealthRetentionService(users, consents, analyses,
            usage, userDays, days, months, jobs, recoveryService, SETTINGS, CLOCK);

    /** 期限ぴったりの試行を復旧候補にする。 */
    @BeforeEach
    void prepare() {
        var expired = state("PROCESSING", NOW);
        when(analyses.findExpiredAttempts("PROCESSING", NOW, 100)).thenReturn(List.of(expired));
        when(analyses.lockState(ATTEMPT)).thenReturn(expired);
        when(usage.find(ATTEMPT)).thenReturn(row);
        when(analyses.recordFailure(eq(ATTEMPT), any(), any(), any(), eq(NOW), any())).thenReturn(1);
    }

    /**
     * 期限超過は未送信だけ解放し、送信済みは保留する。
     *
     * @param before
     *     利用明細の現在状態
     * @param after
     *     復旧後の本体状態
     */
    @ParameterizedTest
    @CsvSource({ "RESERVED, SKIPPED", "SENT, UNKNOWN", "UNKNOWN, UNKNOWN", "RELEASED, SKIPPED", "SETTLED, FAILED" })
    void recoversByReservationState(String before, String after) {
        when(row.usageStatus()).thenReturn(before);
        assertEquals(1, recoveryService.recoverExpired());
        verify(analyses).recordFailure(ATTEMPT, "PROCESSING", after, "EXPIRED", NOW,
                "UNKNOWN".equals(after) ? NOW : NOW.plusDays(30));
        verify(settlementService, times("RESERVED".equals(before) ? 1 : 0)).release(ATTEMPT);
        verify(settlementService, times("SENT".equals(before) ? 1 : 0)).hold(ATTEMPT, null);
        verify(slots).releaseExpired(NOW);
    }

    /** 再起動時に別世代・完了済み・期限前を変更しない。 */
    @Test
    void ignoresNewerAttempts() {
        when(analyses.lockState(ATTEMPT)).thenReturn(null, state("SUCCESS", NOW), state("PROCESSING", NOW.plusSeconds(1)));
        for (int i = 0; i < 3; i++) {
            assertEquals(0, recoveryService.recoverExpired());
        }
        verify(analyses, never()).recordFailure(any(), any(), any(), any(), any(), any());
        verifyNoInteractions(settlementService);
    }

    /** 例外処理が遅れて到着してもコミット済みの結果を書き換えない。 */
    @Test
    void checksStateAfterInterruption() {
        when(analyses.lockState(ATTEMPT)).thenReturn(null, state("SUCCESS", NOW), state("PROCESSING", NOW));
        when(usage.find(ATTEMPT)).thenReturn(null);
        for (int i = 0; i < 3; i++) {
            recoveryService.interrupt(ATTEMPT, "INTERRUPTED");
        }
        verify(analyses).recordFailure(ATTEMPT, "PROCESSING", "SKIPPED", "INTERRUPTED", NOW, NOW.plusDays(30));
        verifyNoInteractions(settlementService);
    }

    /** 証跡未確認での取消、重複精算、状態更新だけの成功を防ぐ。 */
    @Test
    void reconcilesOnlyUnknownAttempts() {
        when(analyses.lockState(ATTEMPT)).thenReturn(null, state("SUCCESS", NOW), state("UNKNOWN", NOW));
        assertThrows(IllegalStateException.class, () -> recoveryService.reconcile(ATTEMPT, true));
        assertThrows(IllegalStateException.class, () -> recoveryService.reconcile(ATTEMPT, false));
        when(row.usageStatus()).thenReturn("SENT");
        assertThrows(IllegalStateException.class, () -> recoveryService.reconcile(ATTEMPT, true));
        when(row.usageStatus()).thenReturn("UNKNOWN", "UNKNOWN", "SETTLED");
        recoveryService.reconcile(ATTEMPT, true);
        recoveryService.reconcile(ATTEMPT, false);
        recoveryService.reconcile(ATTEMPT, false);
        verify(settlementService).settleUnbilled(ATTEMPT, null);
        verify(settlementService).settleMaximum(ATTEMPT);
        verify(analyses, times(3)).recordFailure(ATTEMPT, "UNKNOWN", "FAILED", "RECONCILED", NOW, NOW.plusDays(30));
        when(analyses.recordFailure(any(), any(), any(), any(), any(), any())).thenReturn(0);
        assertThrows(IllegalStateException.class, () -> recoveryService.reconcile(ATTEMPT, false));
    }

    /** 退会した本人だけを処理し、不明分の最大額計上と子行の削除を同時に行う。 */
    @Test
    void anonymizesWithdrawalAndPreservesPendingCharges() {
        when(users.lockDeleteFlag(7)).thenReturn(false, true);
        assertThrows(IllegalStateException.class, () -> retentionService.withdraw(7));
        when(consents.lock(7)).thenReturn(new AiHealthAnalysisConsent(7, true, NOW, null, "v1", 2, true, 3));
        when(consents.stop(7, 2, NOW)).thenReturn(0, 1);
        assertThrows(IllegalStateException.class, () -> retentionService.withdraw(7));
        when(analyses.findUnfinished(7)).thenReturn(List.of(state("UNKNOWN", NOW)));
        when(row.usageStatus()).thenReturn("UNKNOWN");
        retentionService.withdraw(7);
        var order = inOrder(analyses, usage, userDays, consents, settlementService);
        order.verify(analyses).eraseWithdrawn(7, NOW);
        order.verify(settlementService).settleMaximum(ATTEMPT);
        order.verify(usage).deleteExpired(7, LocalDate.of(9999, 12, 31));
        order.verify(analyses).deleteExpired(7, NOW);
        order.verify(userDays).deleteExpired(7, LocalDate.of(9999, 12, 31));
        order.verify(consents).deleteWithdrawn(7);
        when(analyses.findUnfinished(7)).thenReturn(List.of(state("PROCESSING", NOW.plusSeconds(1))));
        when(row.usageStatus()).thenReturn("SENT");
        assertEquals(1, recoveryService.withdraw(7, NOW));
        var expiry = NOW.plusSeconds(1);
        when(analyses.recordFailure(ATTEMPT, "PROCESSING", "SKIPPED", "WITHDRAWN",
                expiry, expiry.plusDays(30))).thenReturn(1);
        assertEquals(0, recoveryService.withdraw(7, expiry));
        verify(settlementService).hold(ATTEMPT, null);
        verify(settlementService, times(2)).settleMaximum(ATTEMPT);
    }

    /** 月末からの保持期限と匿名月次の期限を分け、期限切れ本文の消去を先に行う。 */
    @Test
    void purgesByCalendarMonth() {
        var end = LocalDate.of(2024, 2, 29);
        when(analyses.findExpiredAttempts("PROCESSING", NOW, 100)).thenReturn(List.of());
        when(analyses.eraseExpired(NOW, 100)).thenReturn(100, 1);
        when(analyses.findPurgeOwners(NOW, end, 0, 100)).thenReturn(List.of(7L, 8L));
        when(users.lockDeleteFlag(8)).thenReturn(true);
        assertEquals(0, retentionService.purge());
        var order = inOrder(analyses, usage, days, jobs, months);
        order.verify(analyses, times(2)).eraseExpired(NOW, 100);
        order.verify(usage).deleteExpired(7, end);
        order.verify(analyses).deleteExpired(7, NOW);
        order.verify(analyses).eraseWithdrawn(8, NOW);
        order.verify(days).deleteExpired(end);
        order.verify(jobs).deleteExpired(end);
        order.verify(months).deleteExpired(LocalDate.of(2023, 3, 1));
    }

    /** 設定誤りによる即時削除を拒否する。 */
    @Test
    void rejectsInvalidPeriods() {
        assertThrows(IllegalArgumentException.class, () -> new AiHealthRetention(0, 30, 90, 13));
        assertThrows(IllegalArgumentException.class, () -> new AiHealthRetention(90, -1, 90, 13));
        assertThrows(IllegalArgumentException.class, () -> new AiHealthRetention(90, 30, 0, 13));
        assertThrows(IllegalArgumentException.class, () -> new AiHealthRetention(90, 30, 90, 0));
    }

    /**
     * 試行のロック結果を作る。
     *
     * @param status
     *     分析状態
     * @param expires
     *     実行期限
     * @return 分析本体の状態
     */
    private AiHealthAnalysisState state(String status, LocalDateTime expires) {
        return new AiHealthAnalysisState(7, 88, 3, status, null, 1, null, expires, null);
    }
}
