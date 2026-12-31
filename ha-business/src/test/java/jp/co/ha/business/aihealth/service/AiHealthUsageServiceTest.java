package jp.co.ha.business.aihealth.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import jp.co.ha.business.aihealth.dto.AiHealthConsentStatus;
import jp.co.ha.business.aihealth.service.AiHealthUsagePolicy.Quote;
import jp.co.ha.business.aihealth.service.AiHealthUsageService.Permission;
import jp.co.ha.business.db.crud.AiHealthLedgerService;
import jp.co.ha.business.exception.AiHealthLimitException;
import jp.co.ha.common.system.AiHealthUsageProperties;
import jp.co.ha.common.system.AiHealthUsageProperties.Price;
import jp.co.ha.db.condition.AiHealthAttempt;
import jp.co.ha.db.condition.AiHealthReservation;
import jp.co.ha.db.dto.AiHealthExecution;
import jp.co.ha.db.entity.AiHealthAnalysisJob;
import jp.co.ha.db.entity.AiHealthAnalysisMonth;
import jp.co.ha.db.entity.AiHealthAnalysisUsage;
import jp.co.ha.db.mapper.AiHealthAnalysisJobMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisMonthMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisUsageMapper;

/**
 * 受付・送信許可の各段階で制限と最新同意を検査し、未送信予約だけを取り消す。
 *
 * @version 1.0.0
 */
public class AiHealthUsageServiceTest {

    /** 月末の判定時刻 */
    private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 31, 23, 59);
    /** 利用日 */
    private static final LocalDate DAY = NOW.toLocalDate();
    /** 月初日 */
    private static final LocalDate MONTH = DAY.withDayOfMonth(1);
    /** 本人の試行 */
    private static final AiHealthAttempt ATTEMPT = new AiHealthAttempt(7, 81, 2);
    /** 現行の料金 */
    private static final Price PRICE = new Price("model", "route", "v1", NOW, null, "USD",
            BigDecimal.ONE, BigDecimal.TEN, BigDecimal.ZERO);
    /** 上限が5 USDの試験用利用枠 */
    private static final AiHealthUsageProperties LIMITS = new AiHealthUsageProperties(5, 100, 100, 3000,
            new BigDecimal("5"), List.of(PRICE));
    /** 追加予約で上限と一致する条件 */
    private static final Quote QUOTE = new Quote(LIMITS, 1000, PRICE, BigDecimal.ONE, 35000);
    /** 本体の手動実行条件 */
    private static final AiHealthExecution MANUAL = new AiHealthExecution("WEEKLY", DAY, 1, null, "model",
            "route", false, NOW.plusMinutes(1));
    /** 最新同意 */
    private final AiHealthConsentService consentService = mock(AiHealthConsentService.class);
    /** 本体 */
    private final AiHealthAnalysisMapper analyses = mock(AiHealthAnalysisMapper.class);
    /** 定期 */
    private final AiHealthAnalysisJobMapper jobs = mock(AiHealthAnalysisJobMapper.class);
    /** 月次枠 */
    private final AiHealthAnalysisMonthMapper months = mock(AiHealthAnalysisMonthMapper.class);
    /** 利用明細 */
    private final AiHealthAnalysisUsageMapper usage = mock(AiHealthAnalysisUsageMapper.class);
    /** 共有の予約処理 */
    private final AiHealthLedgerService ledgerService = mock(AiHealthLedgerService.class);
    /** 取消先 */
    private final AiHealthSettlementService settlementService = mock(AiHealthSettlementService.class);
    /** 料金 */
    private final AiHealthUsagePolicy policy = mock(AiHealthUsagePolicy.class);
    /** 対象サービス */
    private final AiHealthUsageService usageService = new AiHealthUsageService(consentService, analyses, jobs,
            months, usage, ledgerService, settlementService, policy, Clock.fixed(NOW.atZone(ZoneId.of("Asia/Tokyo"))
                    .toInstant(), ZoneId.of("Asia/Tokyo")));

    /** 現行の同意と料金を用意する。 */
    @BeforeEach
    void prepare() {
        when(consentService.lock(7)).thenReturn(new AiHealthConsentStatus(true, true, NOW, null, "v1", "v1", 1, 3));
        when(analyses.lockAttempt(ATTEMPT)).thenReturn(MANUAL);
        when(policy.quote(MANUAL, NOW)).thenReturn(QUOTE);
        when(months.lock(MONTH)).thenReturn(new AiHealthAnalysisMonth(MONTH, BigDecimal.TEN,
                BigDecimal.ONE, new BigDecimal("3"), "v1", true));
    }

    /** 事前検査の上界・要求上限・同意・料金設定を確認できなければ枠を取らない。 */
    @Test
    void rejectsBeforeReserving() {
        for (int input : new int[] { 0, 3001 }) {
            assertThrows(IllegalStateException.class, () -> usageService.reserve(ATTEMPT, input, 1, null));
        }
        for (int output : new int[] { 0, 1001 }) {
            assertThrows(IllegalStateException.class, () -> usageService.reserve(ATTEMPT, 1, output, null));
        }
        var job = new AiHealthAnalysisJob("WEEKLY", DAY, "run", 1, NOW, 1, "RUNNING");
        assertThrows(IllegalStateException.class, () -> usageService.reserve(ATTEMPT, 1, 1, job));
        when(policy.quote(MANUAL, NOW)).thenReturn(null);
        assertThrows(IllegalStateException.class, () -> usageService.reserve(ATTEMPT, 1, 1, null));
        when(consentService.lock(7)).thenReturn(new AiHealthConsentStatus(false, false, NOW, NOW, "v1", "v1", 2, 4));
        assertThrows(IllegalStateException.class, () -> usageService.reserve(ATTEMPT, 1, 1, null));
        when(analyses.lockAttempt(ATTEMPT)).thenReturn(null);
        assertThrows(IllegalStateException.class, () -> usageService.reserve(ATTEMPT, 1, 1, null));
        verifyNoInteractions(ledgerService, months, jobs);
    }

    /** 上限一致で許可、未照合・版違い・共有残額不足で拒否する。 */
    @Test
    void reservesFullAmount() {
        var reservation = new AiHealthReservation(DAY, "v1", BigDecimal.ONE, BigDecimal.TEN,
                BigDecimal.ONE, NOW, MANUAL.expiresAt(), null);
        when(ledgerService.reserve(ATTEMPT, reservation, 100, 5, 1)).thenReturn(7L);
        assertEquals(7L, usageService.reserve(ATTEMPT, 3000, 1000, null));
        for (var row : new AiHealthAnalysisMonth[] { null,
                new AiHealthAnalysisMonth(MONTH, BigDecimal.TEN, BigDecimal.ONE, BigDecimal.ONE, "v1", false),
                new AiHealthAnalysisMonth(MONTH, BigDecimal.TEN, BigDecimal.ONE, BigDecimal.ONE, "old", true) }) {
            when(months.lock(MONTH)).thenReturn(row);
            assertThrows(IllegalStateException.class, () -> usageService.reserve(ATTEMPT, 1, 1, null));
        }
        for (var row : List.of(
                new AiHealthAnalysisMonth(MONTH, BigDecimal.TEN, BigDecimal.ONE, new BigDecimal("3.00001"), "v1", true),
                new AiHealthAnalysisMonth(MONTH, BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ZERO, "v1", true))) {
            when(months.lock(MONTH)).thenReturn(row);
            assertTrue(assertThrows(AiHealthLimitException.class, () -> usageService.reserve(ATTEMPT, 1, 1, null))
                    .monthly());
        }
        verify(ledgerService).reserve(ATTEMPT, reservation, 100, 5, 1);
        when(usage.find(ATTEMPT)).thenReturn(mock(AiHealthAnalysisUsage.class));
        assertThrows(IllegalStateException.class, () -> usageService.reserve(ATTEMPT, 1, 1, null));
        verifyNoMoreInteractions(ledgerService);
    }

    /** 定期は対象・実行の所有権・世代を確認し上限まで確保する。 */
    @Test
    void claimsScheduledOnlyForMatchingPeriod() {
        var run = new AiHealthExecution("WEEKLY", DAY, 1, 3L, "model", "route", false, NOW.plusMinutes(1));
        when(analyses.lockAttempt(ATTEMPT)).thenReturn(run);
        when(policy.quote(run, NOW)).thenReturn(QUOTE);
        var job = new AiHealthAnalysisJob("WEEKLY", DAY.plusDays(1), "run", 2, NOW.plusHours(1), 0, "RUNNING");
        for (var invalid : new AiHealthAnalysisJob[] { null, job,
                new AiHealthAnalysisJob("WEEKLY", DAY, "run", 2, NOW, 1, "RUNNING"),
                new AiHealthAnalysisJob("MONTHLY", DAY.plusDays(1), "run", 2, NOW, 1, "RUNNING") }) {
            assertThrows(IllegalStateException.class, () -> usageService.reserve(ATTEMPT, 1, 1, invalid));
        }
        verifyNoInteractions(ledgerService);
        when(jobs.claim(job, NOW, 100)).thenReturn(1);
        usageService.reserve(ATTEMPT, 1, 1, job);
        verify(ledgerService).reserve(ATTEMPT, new AiHealthReservation(DAY, "v1", BigDecimal.ONE, BigDecimal.TEN,
                BigDecimal.ONE, NOW, run.expiresAt(), job.baseDate()), 100, 5, 1);
        when(jobs.releaseClaim(job, NOW)).thenReturn(1, 0);
        usageService.releaseForRebooking(job);
        assertThrows(IllegalStateException.class, () -> usageService.releaseForRebooking(job));
    }

    /** スタブには実費と実通信の許可を一切渡さない。 */
    @Test
    void neverReservesForStub() {
        var stub = new AiHealthExecution("WEEKLY", DAY, 1, null, "model", "route", true, NOW.plusHours(1));
        when(analyses.lockAttempt(ATTEMPT)).thenReturn(stub);
        when(policy.quote(stub, NOW)).thenReturn(new Quote(LIMITS, 1000, null, BigDecimal.ZERO, 0));
        assertEquals(0, usageService.reserve(ATTEMPT, 1, 1, null));
        assertEquals(Permission.STUB, usageService.authorize(ATTEMPT, 0));
        when(policy.quote(stub, NOW)).thenReturn(null);
        assertEquals(Permission.CANCELLED, usageService.authorize(ATTEMPT, 0));
        when(analyses.lockAttempt(ATTEMPT)).thenReturn(MANUAL);
        assertEquals(Permission.CANCELLED, usageService.authorize(ATTEMPT, 0));
        verifyNoInteractions(ledgerService, usage, settlementService, months);
    }

    /** 不明・送信済みに再許可しない。予約済みの場合も送信直前の照合が必要。 */
    @Test
    void checksConditionsAgain() {
        assertThrows(IllegalStateException.class, () -> usageService.authorize(ATTEMPT, 7));
        var row = mock(AiHealthAnalysisUsage.class);
        when(usage.find(ATTEMPT)).thenReturn(row);
        when(row.usageStatus()).thenReturn("SENT");
        assertThrows(IllegalStateException.class, () -> usageService.authorize(ATTEMPT, 7));
        when(row.usageStatus()).thenReturn("RESERVED");
        when(row.reservedUntil()).thenReturn(NOW);
        assertEquals(Permission.CANCELLED, usageService.authorize(ATTEMPT, 7));
        when(row.reservedUntil()).thenReturn(NOW.plusMinutes(1));
        when(row.usageDate()).thenReturn(DAY.minusDays(1));
        assertEquals(Permission.REBOOK, usageService.authorize(ATTEMPT, 7));
        when(row.usageDate()).thenReturn(DAY);
        when(row.priceVersion()).thenReturn("v0");
        assertEquals(Permission.REBOOK, usageService.authorize(ATTEMPT, 7));
        when(row.priceVersion()).thenReturn("v1");
        when(row.modelId()).thenReturn("model");
        when(row.inputRate()).thenReturn(BigDecimal.ONE);
        when(row.outputRate()).thenReturn(BigDecimal.TEN);
        when(row.maxUsd()).thenReturn(BigDecimal.ONE);
        assertThrows(IllegalStateException.class, () -> usageService.authorize(ATTEMPT, 7));
        when(usage.authorize(ATTEMPT, "v1", 1, 7, NOW, NOW.plusSeconds(65))).thenReturn(true);
        assertEquals(Permission.SEND, usageService.authorize(ATTEMPT, 7));
        when(months.lock(MONTH)).thenReturn(null);
        assertEquals(Permission.CANCELLED, usageService.authorize(ATTEMPT, 7));
        when(consentService.lock(7)).thenReturn(new AiHealthConsentStatus(false, false, NOW, NOW, "v1", "v1", 2, 4));
        assertEquals(Permission.CANCELLED, usageService.authorize(ATTEMPT, 7));
        when(analyses.lockAttempt(ATTEMPT)).thenReturn(null);
        assertEquals(Permission.CANCELLED, usageService.authorize(ATTEMPT, 7));
        verify(settlementService, times(6)).release(ATTEMPT);
    }
}
