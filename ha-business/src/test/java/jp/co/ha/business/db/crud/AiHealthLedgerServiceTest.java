package jp.co.ha.business.db.crud;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import jp.co.ha.db.condition.AiHealthAttempt;
import jp.co.ha.db.condition.AiHealthReservation;
import jp.co.ha.db.condition.AiHealthSettlement;
import jp.co.ha.db.entity.AiHealthAnalysisSlot;
import jp.co.ha.db.entity.AiHealthAnalysisUsage;
import jp.co.ha.db.mapper.AiHealthAnalysisDayMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisMonthMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisSlotMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisUsageMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisUserDayMapper;

/**
 * 利用枠を同じ順で更新し、処理できない試行を呼出元の取引に通知することを検証する。
 *
 * @version 1.0.0
 */
public class AiHealthLedgerServiceTest {

    /** 予約日時 */
    private static final LocalDateTime NOW = LocalDateTime.of(2024, 2, 29, 23, 59);
    /** 所有者と試行 */
    private static final AiHealthAttempt ATTEMPT = new AiHealthAttempt(7, 81, 2);
    /** 月次枠 */
    private final AiHealthAnalysisMonthMapper months = mock(AiHealthAnalysisMonthMapper.class);
    /** 全体日次枠 */
    private final AiHealthAnalysisDayMapper days = mock(AiHealthAnalysisDayMapper.class);
    /** 本人日次枠 */
    private final AiHealthAnalysisUserDayMapper users = mock(AiHealthAnalysisUserDayMapper.class);
    /** 同時実行枠 */
    private final AiHealthAnalysisSlotMapper slots = mock(AiHealthAnalysisSlotMapper.class);
    /** 利用明細 */
    private final AiHealthAnalysisUsageMapper usage = mock(AiHealthAnalysisUsageMapper.class);
    /** 取引内の更新処理 */
    private final AiHealthLedgerService ledgerService = new AiHealthLedgerService(months, days, users, slots, usage);

    /** 月の予約失敗、実行枠の未設定、明細なしのいずれも以後の処理を拒否する。 */
    @Test
    void stopsAtConflict() {
        var date = NOW.toLocalDate();
        var rate = new AiHealthReservation(date, "v1", BigDecimal.ONE, BigDecimal.ONE, BigDecimal.TEN,
                NOW, NOW.plusMinutes(1), date);
        assertThrows(IllegalStateException.class, () -> ledgerService.reserve(ATTEMPT, rate, 3, 1, 1));
        verifyNoInteractions(days, users, slots, usage);
        when(months.reserve(date.withDayOfMonth(1), "v1", BigDecimal.TEN)).thenReturn(1);
        when(days.reserve(date, 3)).thenReturn(1);
        assertThrows(IllegalStateException.class, () -> ledgerService.reserve(ATTEMPT, rate, 3, 1, 1));
        verifyNoInteractions(users, usage);
        assertThrows(IllegalStateException.class, () -> ledgerService.release(ATTEMPT, "CANCEL"));
        verify(usage, never()).release(ATTEMPT, "CANCEL");
    }

    /** 月から順に枠を取り、手動だけ本人分も確保する。 */
    @Test
    void reservesInLockOrder() {
        var date = NOW.toLocalDate();
        var month = date.withDayOfMonth(1);
        var rate = new AiHealthReservation(date, "v1", BigDecimal.ONE, BigDecimal.ONE, BigDecimal.TEN,
                NOW, NOW.plusMinutes(1), null);
        when(months.reserve(month, "v1", BigDecimal.TEN)).thenReturn(1);
        when(days.reserve(date, 3)).thenReturn(1);
        when(users.reserve(7, date, 1)).thenReturn(1);
        when(slots.lock(1)).thenReturn(new AiHealthAnalysisSlot(1, null, null, 3, null));
        when(usage.reserve(ATTEMPT, rate)).thenReturn(1);
        when(slots.acquire(1, 3, ATTEMPT, NOW, rate.reservedUntil())).thenReturn(1);
        assertEquals(4, ledgerService.reserve(ATTEMPT, rate, 3, 1, 1));
        var order = inOrder(months, days, users, slots, usage);
        order.verify(months).reserve(month, "v1", BigDecimal.TEN);
        order.verify(days).ensure(date, month);
        order.verify(days).reserve(date, 3);
        order.verify(users).ensure(7, date);
        order.verify(users).reserve(7, date, 1);
        order.verify(slots).lock(1);
        order.verify(usage).reserve(ATTEMPT, rate);
        order.verify(slots).acquire(1, 3, ATTEMPT, NOW, rate.reservedUntil());
    }

    /** 明細に保存した利用日と最大額を使い、送信済みと未送信で消費回数を区別する。 */
    @Test
    void usesOriginalReservation() {
        var date = NOW.toLocalDate();
        var row = mock(AiHealthAnalysisUsage.class);
        when(usage.find(ATTEMPT)).thenReturn(row);
        when(row.usageDate()).thenReturn(date);
        when(row.maxUsd()).thenReturn(BigDecimal.TEN);
        when(months.settle(date.withDayOfMonth(1), BigDecimal.TEN, BigDecimal.ONE)).thenReturn(1);
        when(days.settle(date, true)).thenReturn(1);
        when(users.settle(7, date, true)).thenReturn(1);
        var settlement = new AiHealthSettlement(BigDecimal.ONE, 1, 2, 3, "SUCCESS", "fixture");
        when(usage.settle(ATTEMPT, settlement)).thenReturn(1);
        ledgerService.settle(ATTEMPT, settlement);
        verify(users).settle(7, date, true);
        when(row.baseDate()).thenReturn(date);
        when(months.settle(date.withDayOfMonth(1), BigDecimal.TEN, BigDecimal.ZERO)).thenReturn(1);
        when(days.settle(date, false)).thenReturn(1);
        when(usage.release(ATTEMPT, "CANCEL")).thenReturn(1);
        ledgerService.release(ATTEMPT, "CANCEL");
        verify(usage).release(ATTEMPT, "CANCEL");
        verifyNoMoreInteractions(users);
    }
}
