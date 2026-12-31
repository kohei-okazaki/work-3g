package jp.co.ha.business.aihealth.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.transaction.TransactionSystemException;

import jp.co.ha.business.aihealth.dto.AiHealthAdvice;
import jp.co.ha.business.aihealth.dto.AiHealthAggregation;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisPeriod;
import jp.co.ha.business.aihealth.dto.AiHealthConsentStatus;
import jp.co.ha.business.aihealth.dto.AiHealthGenerationResult;
import jp.co.ha.business.aihealth.dto.AiHealthGenerationResult.Error;
import jp.co.ha.business.aihealth.service.AiHealthExecutionService.ReservationRejected;
import jp.co.ha.business.aihealth.service.AiHealthPromptBuilder.Preparation;
import jp.co.ha.business.aihealth.service.AiHealthPromptBuilder.Prepared;
import jp.co.ha.business.aihealth.service.AiHealthSettlementService.Result;
import jp.co.ha.business.aihealth.service.AiHealthUsageService.Authorization;
import jp.co.ha.business.aihealth.service.AiHealthUsageService.Permission;
import jp.co.ha.business.exception.AiHealthLimitException;
import jp.co.ha.business.exception.BusinessErrorCode;
import jp.co.ha.common.aws.BedrockResponse;
import jp.co.ha.db.condition.AiHealthAttempt;
import jp.co.ha.db.condition.AiHealthHistoryCondition;
import jp.co.ha.db.dto.AiHealthAnalysisResult;
import jp.co.ha.db.dto.AiHealthAnalysisState;
import jp.co.ha.db.dto.AiHealthExecution;
import jp.co.ha.db.dto.AiHealthHistoryItem;
import jp.co.ha.db.dto.AiHealthHistoryRow;
import jp.co.ha.db.entity.AiHealthAnalysis;
import jp.co.ha.db.entity.AiHealthAnalysisJob;
import jp.co.ha.db.mapper.AiHealthAnalysisMapper;

/**
 * 集計と送信許可から結果確定までの分岐、照会と課金の境界を検査する。
 *
 * @version 1.0.0
 */
public class AiHealthAnalysisServiceTest {

    /** 期間末日 */
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 30, 10, 0);
    /** 日本の判定時刻 */
    private static final Clock CLOCK = Clock.fixed(NOW.atZone(ZoneId.of("Asia/Tokyo")).toInstant(), ZoneId.of("Asia/Tokyo"));
    /** 受付後の試行 */
    private static final AiHealthAttempt ATTEMPT = new AiHealthAttempt(7, 81, 1);
    /** 同意の設定 */
    private static final AiHealthConsentStatus CONSENT = new AiHealthConsentStatus(true, true, NOW, null, "v1", "v1", 1, 2);
    /** 週間実行 */
    private static final AiHealthExecution WEEK = new AiHealthExecution("WEEKLY", NOW.toLocalDate(), 1,
            null, "model", "region", false, NOW.plusMinutes(2));
    /** 検証された項目だけを含む回答 */
    private static final AiHealthAdvice ADVICE = new AiHealthAdvice("要約", "分析", null, null, null,
            List.of("提案"), List.of(), List.of());
    /** 通信結果 */
    private static final BedrockResponse RESPONSE = new BedrockResponse(List.of(), "end_turn", 30, 10, 40, "id", false);
    /** 生成成功 */
    private static final AiHealthGenerationResult VALID = new AiHealthGenerationResult(ADVICE, null, RESPONSE);
    /** 本人の成功結果 */
    private static final AiHealthAnalysisResult DETAIL = new AiHealthAnalysisResult(81, "WEEKLY", "MANUAL",
            NOW.toLocalDate().minusDays(6), NOW.toLocalDate(), NOW, false, "{}", "model", "v1", 30, 10, 40, BigDecimal.ONE);
    /** 設定 */
    private final MockEnvironment env = new MockEnvironment().withProperty("aws.bedrock.enabled", "true")
            .withProperty("aws.region", "region").withProperty("aws.bedrock.stubflag", "false")
            .withProperty("ai-health.consent-version", "v1");
    /** 認可条件 */
    private final AiHealthConsentService consentService = mock(AiHealthConsentService.class);
    /** 集計 */
    private final AiHealthAggregationService aggregationService = mock(AiHealthAggregationService.class);
    /** 生成 */
    private final AiHealthGenerationService generationService = mock(AiHealthGenerationService.class);
    /** 本体 */
    private final AiHealthAnalysisMapper analyses = mock(AiHealthAnalysisMapper.class);
    /** 実通信の試行 */
    private final AiHealthExecutionService.Decision decision = new AiHealthExecutionService.Decision(ATTEMPT, 3, null);
    /** 予約と許可 */
    private final AiHealthUsageService usageService = mock(AiHealthUsageService.class);
    /** 料金確定 */
    private final AiHealthSettlementService settlementService = mock(AiHealthSettlementService.class);
    /** 中断処理 */
    private final AiHealthRecoveryService recoveryService = mock(AiHealthRecoveryService.class);
    /** 準備済み要求 */
    private final Prepared prompt = mock(Prepared.class);
    /** 送信許可 */
    private final Authorization permit = mock(Authorization.class);
    /** 履歴照会 */
    private final AiHealthAnalysisHistoryService historyService = new AiHealthAnalysisHistoryService(
            analyses, aggregationService, CLOCK, env);
    /** 更新処理 */
    private final AiHealthExecutionService executionService = new AiHealthExecutionService(consentService, analyses,
            usageService, settlementService, historyService, CLOCK, new AiHealthRetention(90, 30, 90, 13));
    /** 手動と定期の共通処理 */
    private final AiHealthAnalysisService analysisService = new AiHealthAnalysisService(consentService, aggregationService,
            generationService, executionService, recoveryService, env, CLOCK);

    /** 本人の実行が一度だけ成功する設定を用意する。 */
    @BeforeEach
    void prepare() {
        when(consentService.find(7)).thenReturn(CONSENT);
        when(consentService.lock(7)).thenReturn(CONSENT);
        when(aggregationService.aggregate(eq(7L), any())).thenReturn(Optional.of(
                new AiHealthAggregation(mock(AiHealthAnalysisInput.class), "digest")));
        when(analyses.matchesInput(7, 81, "digest")).thenReturn(true);
        when(generationService.prepare(any())).thenReturn(new Preparation(prompt, null));
        when(analyses.insert(any())).thenAnswer(call -> {
            call.getArgument(0, AiHealthAnalysis.class).setAnalysisId(81L);
            return 1;
        });
        when(usageService.reserve(eq(ATTEMPT), anyInt(), anyInt(), any())).thenReturn(3L);
        when(analyses.lockAttempt(ATTEMPT)).thenReturn(WEEK);
        when(analyses.findProcessing(7)).thenReturn(null);
        when(analyses.lockState(ATTEMPT)).thenReturn(state("PROCESSING"));
        when(usageService.authorize(ATTEMPT, 3, prompt)).thenReturn(permit);
        when(permit.permission()).thenReturn(Permission.SEND);
        when(generationService.generate(permit)).thenReturn(VALID);
        when(analyses.recordFailure(eq(ATTEMPT), eq("PROCESSING"), anyString(), anyString(), eq(NOW), any())).thenReturn(1);
        when(analyses.succeed(eq(ATTEMPT), eq("PROCESSING"), anyString(), eq(NOW), eq(NOW.plusDays(90)))).thenReturn(1);
        when(analyses.findDetail(7, 81, false, NOW)).thenReturn(DETAIL);
    }

    /** 確認から日付が変わった場合と、停止・再同意した場合は集計前に拒否する。 */
    @Test
    void requiresConfirmedPeriodAndConsent() {
        var end = NOW.toLocalDate();
        assertEquals("PERIOD_CHANGED", analysisService.manual(7, 7, end.minusDays(1), 1).errorCode());
        assertEquals("CONSENT_CHANGED", analysisService.manual(7, 7, end, 0).errorCode());
        verifyNoInteractions(aggregationService, generationService, usageService);
        assertEquals("SUCCESS", analysisService.manual(7, 7, end, 1).status());
    }

    /** ロールバック後も上限を区別し、予約拒否では送信しない。 */
    @Test
    void distinguishesDailyAndMonthlyLimits() {
        when(usageService.reserve(eq(ATTEMPT), anyInt(), anyInt(), any()))
                .thenThrow(new AiHealthLimitException(false), new AiHealthLimitException(true));
        assertEquals("DAILY_LIMIT", analysisService.manual(7, 7).errorCode());
        assertEquals("MONTHLY_BUDGET", analysisService.manual(7, 7).errorCode());
        verify(generationService, never()).generate(any());
    }

    /** 予約拒否の原因を保持し、予約処理自体の障害は見送りに変換しない。 */
    @Test
    void wrapsOnlyReservationRejections() {
        var row = new AiHealthAnalysis(7, "WEEKLY", "MANUAL", DETAIL.startDate(), DETAIL.endDate(), "digest",
                "model", "route", "v1", false, 1, null, NOW, NOW.plusMinutes(1));
        var limit = new AiHealthLimitException(false);
        var conflict = new IllegalStateException("予約競合");
        var outage = new DataAccessResourceFailureException("接続失敗");
        when(usageService.reserve(eq(ATTEMPT), anyInt(), anyInt(), any())).thenThrow(limit, conflict, outage);
        for (var cause : List.of(limit, conflict)) {
            var failure = assertThrows(ReservationRejected.class, () -> executionService.accept(row, prompt, null));
            assertSame(cause, failure.getCause());
            assertSame(BusinessErrorCode.AI_HEALTH_RESERVATION_REJECTED, failure.getErrorCode());
            assertEquals("AI健康分析の利用枠を確保できませんでした", failure.getDetail());
        }
        assertSame(outage, assertThrows(DataAccessResourceFailureException.class, () -> analysisService.manual(7, 7)));
        verify(generationService, never()).generate(any());
        verifyNoInteractions(settlementService);
    }

    /** 本文検証後の8項目だけを保存し、精算と結果の関連を維持する。 */
    @Test
    void persistsOnlyValidatedAnswer() {
        var result = analysisService.manual(7, 7);
        assertEquals("SUCCESS", result.status());
        assertEquals(DETAIL, result.result());
        assertFalse(result.toString().contains("要約"));
        var order = inOrder(settlementService, analyses);
        order.verify(settlementService).settle(ATTEMPT, RESPONSE, true, BigDecimal.ZERO);
        order.verify(analyses).succeed(eq(ATTEMPT), eq("PROCESSING"),
                argThat(json -> json.contains("要約") && json.contains("bodyAnalysis") && !json.contains("digest")),
                eq(NOW), eq(NOW.plusDays(90)));
    }

    /** 取得・準備・予約の段階ごとの拒否は、後続の生成と精算を行わない。 */
    @Test
    void rejectsBeforeSending() {
        when(consentService.find(7)).thenReturn(mock(AiHealthConsentStatus.class), CONSENT);
        assertEquals("DISABLED", analysisService.manual(7, 7).errorCode());
        env.setProperty("aws.bedrock.enabled", "false");
        assertEquals("DISABLED", analysisService.manual(7, 30).errorCode());
        verifyNoInteractions(aggregationService);
        env.setProperty("aws.bedrock.enabled", "true");
        when(consentService.lock(7)).thenReturn(mock(AiHealthConsentStatus.class), CONSENT);
        assertEquals("CONSENT_CHANGED", analysisService.manual(7, 7).errorCode());
        when(analyses.findProcessing(7)).thenReturn(65L, null);
        assertEquals("BUSY", analysisService.manual(7, 7).errorCode());
        when(usageService.reserve(eq(ATTEMPT), anyInt(), anyInt(), any())).thenThrow(IllegalStateException.class);
        assertEquals("RESERVATION_REJECTED", analysisService.manual(7, 7).errorCode());
        when(generationService.prepare(any())).thenReturn(new Preparation(null, Error.INPUT_LIMIT_EXCEEDED));
        assertEquals("INPUT_LIMIT_EXCEEDED", analysisService.manual(7, 7).errorCode());
        when(aggregationService.aggregate(eq(7L), any())).thenReturn(Optional.empty());
        assertEquals("INSUFFICIENT_DATA", analysisService.manual(7, 7).errorCode());
        verify(generationService, never()).generate(any());
        verifyNoInteractions(settlementService);
    }

    /** 週間・月間・処理中・保留の再取得では利用枠を消費しない。 */
    @Test
    void noReservationForDuplicates() {
        when(analyses.lockDuplicate(any())).thenReturn(state("SUCCESS"), state("PROCESSING"), state("UNKNOWN"),
                state("FAILED"), state("SUCCESS"));
        assertTrue(analysisService.scheduled(7, job("WEEKLY")).reused());
        assertEquals("PROCESSING", analysisService.manual(7, 7).status());
        assertEquals("UNKNOWN", analysisService.manual(7, 7).status());
        assertEquals("FAILED", analysisService.scheduled(7, job("MONTHLY")).status());
        when(analyses.matchesInput(7, 81, "digest")).thenReturn(false);
        assertEquals("INVALIDATED", analysisService.manual(7, 7).errorCode());
        assertThrows(IllegalArgumentException.class, () -> analysisService.scheduled(7, job("INVALID")));
        when(consentService.find(7)).thenReturn(new AiHealthConsentStatus(true, false, NOW, null, "v1", "v1", 1, 3));
        assertEquals("DISABLED", analysisService.scheduled(7, job("WEEKLY")).errorCode());
        verifyNoInteractions(usageService, settlementService);
    }

    /** 失敗・見送り・失効・期限到達の場合だけ同じ分析の新しい試行を予約する。 */
    @Test
    void advancesAttemptNumberOnlyWhenRetryable() {
        when(analyses.lockDuplicate(any())).thenReturn(state("FAILED"), state("SKIPPED"),
                new AiHealthAnalysisState(7, 81, 1, "SUCCESS", null, 1, null, NOW.plusDays(5), NOW),
                new AiHealthAnalysisState(7, 81, 1, "SUCCESS", null, 1, null, NOW, null));
        var row = new AiHealthAnalysis(7, "WEEKLY", "MANUAL", DETAIL.startDate(), DETAIL.endDate(), "digest",
                "model", "route", "v1", false, 1, null, NOW, NOW.plusMinutes(1));
        when(analyses.retry(row, 81, 1)).thenReturn(1, 1, 1, 1, 0);
        for (int i = 0; i < 4; i++) {
            assertEquals(new AiHealthAttempt(7, 81, 2), executionService.accept(row, prompt, null).attempt());
        }
        assertThrows(IllegalStateException.class, () -> executionService.accept(row, prompt, null));
    }

    /** 直前の撤回と元記録の変更で未送信のまま中止する。 */
    @Test
    void cancelsChangedInput() {
        when(analyses.matchesInput(7, 81, "digest")).thenReturn(false);
        var changed = analysisService.manual(7, 7);
        assertEquals("SKIPPED", changed.status());
        assertEquals("INPUT_CHANGED", changed.errorCode());
        verify(settlementService).release(ATTEMPT);
        verify(analyses).recordFailure(ATTEMPT, "PROCESSING", "SKIPPED", "INPUT_CHANGED", NOW, NOW.plusDays(30));
        when(analyses.lockAttempt(ATTEMPT)).thenReturn(null);
        when(permit.permission()).thenReturn(Permission.CANCELLED);
        assertEquals("CANCELLED", analysisService.manual(7, 7).errorCode());
        verify(generationService, never()).generate(any());
    }

    /** 日替わりの再予約も同じ対象期間と同意で一度まで許可する。 */
    @Test
    void stopsRepeatedRebooking() {
        when(permit.permission()).thenReturn(Permission.REBOOK);
        assertEquals("REBOOK", analysisService.manual(7, 30).errorCode());
        verify(usageService, times(2)).reserve(eq(ATTEMPT), anyInt(), anyInt(), isNull());
        verify(generationService, never()).generate(any());
    }

    /** 送信前の日替わりで定期の同じ本人を二重に数えない。 */
    @Test
    void rebooksOneScheduledCandidate() {
        var job = job("WEEKLY");
        var rebook = mock(Authorization.class);
        when(rebook.permission()).thenReturn(Permission.REBOOK);
        when(usageService.authorize(ATTEMPT, 3, prompt)).thenReturn(rebook, permit);
        assertEquals("SUCCESS", analysisService.scheduled(7, job).status());
        verify(usageService).releaseForRebooking(job);
        verify(usageService, times(2)).reserve(eq(ATTEMPT), anyInt(), anyInt(), eq(job));
        verify(generationService).generate(permit);
    }

    /** 結果確定の直後に応答だけを失っても、明細は二度精算しない。 */
    @Test
    void rechecksBeforeRetryingPersistence() {
        when(analyses.lockState(ATTEMPT)).thenReturn(state("PROCESSING"), state("SUCCESS"));
        when(analyses.succeed(eq(ATTEMPT), any(), any(), any(), any())).thenThrow(new TransactionSystemException("fixture"));
        assertEquals(DETAIL, analysisService.manual(7, 7).result());
        verify(generationService).generate(permit);
        verify(settlementService).settle(ATTEMPT, RESPONSE, true, BigDecimal.ZERO);
        verify(analyses, times(2)).lockState(ATTEMPT);
    }

    /** 同じ試行の精算が繰り返し失敗した場合は復旧側へ渡して異常を通知する。 */
    @Test
    void failsClosedOnSettlementFailure() {
        when(settlementService.settle(any(), any(), anyBoolean(), any()))
                .thenThrow(new DataAccessResourceFailureException("first"), new DataAccessResourceFailureException("second"));
        var failure = assertThrows(DataAccessResourceFailureException.class, () -> analysisService.manual(7, 7));
        assertEquals(1, failure.getSuppressed().length);
        verify(generationService).generate(permit);
        verify(recoveryService).interrupt(ATTEMPT, "FINALIZATION_FAILED");
    }

    /** 送信許可の確定結果が不明なら再照会を依頼して通信しない。 */
    @Test
    void interruptsUncertainAuthorization() {
        when(usageService.authorize(ATTEMPT, 3, prompt)).thenThrow(new TransactionSystemException("fixture"));
        assertThrows(TransactionSystemException.class, () -> analysisService.manual(7, 7));
        verify(recoveryService).interrupt(ATTEMPT, "INTERRUPTED");
        verify(generationService, never()).generate(any());
    }

    /**
     * 検証できない本文を破棄し、送信結果によって消費回数と予約保持を分ける。
     *
     * @param error
     *     生成側のエラー
     */
    @ParameterizedTest
    @EnumSource(value = Error.class, names = { "COMMUNICATION_FAILED", "MODEL_UNAVAILABLE", "NOT_AUTHORIZED",
            "RESULT_UNKNOWN", "INVALID_CONTENT" })
    void chargesIndependentlyOfValidation(Error error) {
        var response = error == Error.INVALID_CONTENT ? RESPONSE : null;
        when(settlementService.hold(ATTEMPT, null)).thenReturn(Result.UNKNOWN);
        var result = executionService.finish(decision, new AiHealthGenerationResult(null, error, response));
        if (error == Error.RESULT_UNKNOWN) {
            assertEquals("UNKNOWN", result.status());
            verify(settlementService).hold(ATTEMPT, null);
        } else {
            assertEquals("FAILED", result.status());
            if (response == null) {
                verify(settlementService).settleUnbilled(ATTEMPT, null);
            } else {
                verify(settlementService).settle(ATTEMPT, RESPONSE, false, BigDecimal.ZERO);
            }
        }
        verify(analyses, never()).succeed(any(), any(), any(), any(), any());
    }

    /** 撤回・中断・削除・別世代からの応答では本文を保存しない。 */
    @Test
    void discardsStaleResults() {
        when(analyses.lockState(ATTEMPT)).thenReturn(null, state("UNKNOWN"),
                new AiHealthAnalysisState(7, 81, 1, "PROCESSING", null, 1, null, NOW, null), state("PROCESSING"));
        assertEquals("STALE_ATTEMPT", executionService.finish(decision, VALID).errorCode());
        assertEquals("UNKNOWN", executionService.finish(decision, VALID).status());
        assertEquals("INVALIDATED", executionService.finish(decision, VALID).errorCode());
        when(analyses.lockAttempt(ATTEMPT)).thenReturn(null);
        assertEquals("INVALIDATED", executionService.finish(decision, VALID).errorCode());
        verify(settlementService, times(2)).settle(ATTEMPT, RESPONSE, false, BigDecimal.ZERO);
        verify(analyses, never()).succeed(any(), any(), any(), any(), any());
    }

    /** 同一ページの同じ期間を一度だけ集計し、旧入力を除外する。別の照会には集計を持ち越さない。 */
    @Test
    void rechecksEachPeriodOncePerPage() {
        var end = NOW.toLocalDate();
        var current = new AiHealthHistoryItem(81, "WEEKLY", "MANUAL", end.minusDays(6), end, NOW, false, "current");
        var old = new AiHealthHistoryItem(82, "WEEKLY", "SCHEDULED", end.minusDays(6), end, NOW, false, "old");
        var monthly = new AiHealthHistoryItem(83, "MONTHLY", "MANUAL", end.minusDays(29), end, NOW, false, "monthly");
        when(analyses.findHistory(any())).thenReturn(List.of(historyRow(current, "digest"),
                historyRow(old, "previous"), historyRow(monthly, "digest")));
        var page = historyService.history(7, null, null, null, 0);
        assertEquals(List.of(current, monthly), page.items());
        verify(aggregationService, times(2)).aggregate(eq(7L), any());
        when(aggregationService.aggregate(eq(7L), any())).thenReturn(Optional.empty());
        assertTrue(historyService.history(7, null, null, null, 0).items().isEmpty());
        verify(aggregationService, times(4)).aggregate(eq(7L), any());
        verify(analyses, never()).matchesInput(anyLong(), anyLong(), any());
        verifyNoInteractions(generationService, usageService);
    }

    /** 無効時も保存済みの本人照会を利用でき、モードを混ぜない。 */
    @Test
    void filtersHistoryByOwnerModeAndDigest() {
        var end = NOW.toLocalDate();
        var query = new AiHealthHistoryCondition(7, false, NOW, "WEEKLY", end, end, 40, 20);
        var item = new AiHealthHistoryItem(81, "WEEKLY", "MANUAL", DETAIL.startDate(), end, NOW, false, "fixture");
        var row = historyRow(item, "digest");
        when(analyses.findHistory(query)).thenReturn(List.of(row));
        when(analyses.countHistory(query)).thenReturn(41L);
        when(analyses.findHistory(new AiHealthHistoryCondition(7, false, NOW, "WEEKLY", null, null, 0, 1)))
                .thenReturn(List.of(row));
        when(analyses.findLatest(7, false, "v1", NOW)).thenReturn(DETAIL);
        when(analyses.findVisibleState(7, 81, false, NOW)).thenReturn(state("SUCCESS"));
        env.setProperty("aws.bedrock.enabled", "false");
        assertTrue(historyService.state(7, 81).isPresent());
        assertEquals(DETAIL, historyService.latest(7).orElseThrow());
        assertEquals(DETAIL, historyService.latest(7, "WEEKLY").orElseThrow());
        var page = historyService.history(7, "WEEKLY", end, end, 2);
        assertEquals(41, page.total());
        assertEquals(List.of(item), page.items());
        assertFalse(page.toString().contains("fixture"));
        when(analyses.matchesInput(7, 81, "digest")).thenReturn(false);
        assertTrue(historyService.detail(7, 81).isEmpty());
        when(analyses.findHistory(query)).thenReturn(List.of(historyRow(item, "previous")));
        assertTrue(historyService.history(7, "WEEKLY", end, end, 2).items().isEmpty());
        env.setProperty("aws.bedrock.stubflag", "true");
        assertTrue(historyService.latest(7).isEmpty());
        assertTrue(historyService.state(7, 81).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> historyService.history(0, null, null, null, 0));
        assertThrows(IllegalArgumentException.class, () -> historyService.history(7, null, null, null, -1));
        assertThrows(IllegalArgumentException.class, () -> historyService.history(7, "OTHER", null, null, 0));
        assertThrows(IllegalArgumentException.class, () -> historyService.history(7, null, end, end.minusDays(1), 0));
        assertTrue(historyService.history(7, null, end, null, 0).items().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> AiHealthAnalysisPeriod.ending("OTHER", end));
        assertEquals(30, AiHealthAnalysisPeriod.ending("MONTHLY", end).days());
        verifyNoInteractions(generationService, usageService);
    }

    /**
     * 本人の表示用概要に照合前の入力識別値を付ける。
     *
     * @param item
     *     期待する概要
     * @param digest
     *     保存時の入力識別値
     * @return 検索結果の行
     */
    private AiHealthHistoryRow historyRow(AiHealthHistoryItem item, String digest) {
        return new AiHealthHistoryRow(item.analysisId(), item.periodType(), item.executionType(), item.startDate(),
                item.endDate(), item.completedAt(), item.stub(), item.summary(), digest);
    }

    /**
     * 試験対象の現在の試行を作る。
     *
     * @param status
     *     実行状態
     * @return 本人の試行
     */
    private AiHealthAnalysisState state(String status) {
        return new AiHealthAnalysisState(7, 81, 1, status, null, 1, null, NOW.plusMinutes(3), null);
    }

    /**
     * 翌日の定期処理の進捗を作る。
     *
     * @param type
     *     週間または月間
     * @return 定期実行
     */
    private AiHealthAnalysisJob job(String type) {
        return new AiHealthAnalysisJob(type, NOW.toLocalDate(), "fixture", 1, NOW.plusDays(2), 0, "RUNNING");
    }
}
