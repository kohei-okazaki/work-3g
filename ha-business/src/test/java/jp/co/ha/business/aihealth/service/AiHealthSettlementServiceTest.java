package jp.co.ha.business.aihealth.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.Test;

import jp.co.ha.business.aihealth.service.AiHealthSettlementService.Result;
import jp.co.ha.business.db.crud.AiHealthLedgerService;
import jp.co.ha.common.aws.BedrockResponse;
import jp.co.ha.db.condition.AiHealthAttempt;
import jp.co.ha.db.condition.AiHealthSettlement;
import jp.co.ha.db.dto.AiHealthExecution;
import jp.co.ha.db.entity.AiHealthAnalysisSlot;
import jp.co.ha.db.entity.AiHealthAnalysisUsage;
import jp.co.ha.db.mapper.AiHealthAnalysisMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisSlotMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisUsageMapper;

/**
 * 既知の使用量、追加費用、未確定の送信を回答の採否と別に扱うことを確認する。
 *
 * @version 1.0.0
 */
public class AiHealthSettlementServiceTest {

    /** 対象試行 */
    private static final AiHealthAttempt ATTEMPT = new AiHealthAttempt(7, 9, 1);
    /** 日本時間の判定時刻 */
    private static final Clock CLOCK = Clock.fixed(Instant.EPOCH, ZoneId.of("Asia/Tokyo"));
    /** 業務時計の日時 */
    private static final LocalDateTime NOW = LocalDateTime.now(CLOCK);
    /** 利用明細 */
    private final AiHealthAnalysisUsageMapper usage = mock(AiHealthAnalysisUsageMapper.class);
    /** 通信枠 */
    private final AiHealthAnalysisSlotMapper slots = mock(AiHealthAnalysisSlotMapper.class);
    /** 分析本体 */
    private final AiHealthAnalysisMapper analyses = mock(AiHealthAnalysisMapper.class);
    /** 台帳の振替 */
    private final AiHealthLedgerService ledgerService = mock(AiHealthLedgerService.class);
    /** 精算対象 */
    private final AiHealthSettlementService settlementService = new AiHealthSettlementService(ledgerService,
            usage, slots, analyses, CLOCK);

    /** 追加機能の金額も含め、破棄された応答の使用分を予約時の単価で計上する。 */
    @Test
    void settlesKnownUsage() {
        var row = mock(AiHealthAnalysisUsage.class);
        when(usage.find(ATTEMPT)).thenReturn(row);
        when(row.inputRate()).thenReturn(new BigDecimal("0.072"));
        when(row.outputRate()).thenReturn(new BigDecimal("0.288"));
        when(row.maxUsd()).thenReturn(new BigDecimal("0.000504"));
        var response = response(1500, 500, 2000);
        assertEquals(Result.SETTLED, settlementService.settle(ATTEMPT, response, false, new BigDecimal("0.0001")));
        verify(ledgerService).settle(ATTEMPT, new AiHealthSettlement(new BigDecimal("0.000352000000"),
                1500, 500, 2000, "DISCARDED", "fixture"));
        assertEquals(Result.OVERRUN, settlementService.settle(ATTEMPT, response(3000, 1001, null), true, BigDecimal.ZERO));
        verify(ledgerService).settle(ATTEMPT, new AiHealthSettlement(new BigDecimal("0.000504288000"),
                3000, 1001, null, "SUCCESS", "fixture"));
    }

    /** 時間切れ、不明な入力・出力・追加額、矛盾した合計を未課金とみなさない。 */
    @Test
    void keepsUnknownCharges() {
        assertThrows(IllegalStateException.class, () -> settlementService.hold(ATTEMPT, null));
        when(usage.hold(ATTEMPT, null, "UNKNOWN")).thenReturn(1);
        assertEquals(Result.UNKNOWN, settlementService.hold(ATTEMPT, null));
        when(usage.hold(ATTEMPT, "fixture", "USAGE_UNKNOWN")).thenReturn(1);
        for (var response : List.of(response(null, 0, null), response(1, null, 1), response(-1, 2, 1),
                response(1, -1, 0), response(1, 1, 1))) {
            assertEquals(Result.UNKNOWN, settlementService.settle(ATTEMPT, response, true, BigDecimal.ZERO));
        }
        assertEquals(Result.UNKNOWN, settlementService.settle(ATTEMPT, response(1, 2, 3), true, null));
        assertEquals(Result.UNKNOWN, settlementService.settle(ATTEMPT, response(1, 2, 3), true, BigDecimal.ONE.negate()));
        verifyNoInteractions(ledgerService, slots);
    }

    /** スタブ応答を実費に加算せず、実通信の誤った応答で予約を消さない。 */
    @Test
    void separatesStubByAttempt() {
        var response = new BedrockResponse(List.of(), "end_turn", 0, 0, 0, null, true);
        when(analyses.lockAttempt(ATTEMPT)).thenReturn(new AiHealthExecution("WEEKLY", NOW.toLocalDate(),
                1, null, "model", "route", true, NOW.plusMinutes(1)));
        assertEquals(Result.STUB, settlementService.settle(ATTEMPT, response, true, BigDecimal.ZERO));
        verifyNoInteractions(ledgerService, slots, usage);
        when(analyses.lockAttempt(ATTEMPT)).thenReturn(null);
        when(usage.hold(ATTEMPT, null, "MODE_MISMATCH")).thenReturn(1);
        assertEquals(Result.UNKNOWN, settlementService.settle(ATTEMPT, response, true, BigDecimal.ZERO));
    }

    /** 照合後に最大額を計上する場合と未課金が判明した場合を分け、別試行の枠は解放しない。 */
    @Test
    void resolvesAndReleasesOnlyOwnedSlot() {
        assertThrows(IllegalStateException.class, () -> settlementService.settleMaximum(ATTEMPT));
        var row = mock(AiHealthAnalysisUsage.class);
        when(usage.find(ATTEMPT)).thenReturn(row);
        when(row.maxUsd()).thenReturn(BigDecimal.ONE);
        assertThrows(IllegalStateException.class, () -> settlementService.settleMaximum(ATTEMPT));
        when(row.usageStatus()).thenReturn("UNKNOWN");
        when(slots.lock(1)).thenReturn(new AiHealthAnalysisSlot(1, 10L, 1, 3, NOW));
        assertEquals(Result.SETTLED, settlementService.settleMaximum(ATTEMPT));
        verify(ledgerService).settle(ATTEMPT, new AiHealthSettlement(BigDecimal.ONE, null, null, null, "MAXIMUM", null));
        when(slots.lock(1)).thenReturn(new AiHealthAnalysisSlot(1, 9L, 2, 4, NOW));
        assertEquals(Result.SETTLED, settlementService.settleUnbilled(ATTEMPT, "fixture"));
        verify(ledgerService).settle(ATTEMPT,
                new AiHealthSettlement(BigDecimal.ZERO, null, null, null, "UNBILLED", "fixture"));
        verify(slots, never()).release(anyInt(), anyLong(), any(), any());
        when(slots.lock(1)).thenReturn(new AiHealthAnalysisSlot(1, 9L, 1, 7, NOW));
        assertThrows(IllegalStateException.class, () -> settlementService.release(ATTEMPT));
        when(slots.release(1, 7, ATTEMPT, NOW)).thenReturn(1);
        settlementService.release(ATTEMPT);
        verify(ledgerService, times(2)).release(ATTEMPT, "CANCELLED");
    }

    /**
     * 本文を含まない実使用量を用意する。
     *
     * @param input
     *     入力トークン数
     * @param output
     *     出力トークン数
     * @param total
     *     報告された合計
     * @return モックの通信結果
     */
    private BedrockResponse response(Integer input, Integer output, Integer total) {
        return new BedrockResponse(List.of(), "end_turn", input, output, total, "fixture", false);
    }
}
