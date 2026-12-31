package jp.co.ha.business.component;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.mysql.MySQLContainer;

import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Body;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Coverage;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.GoalTiming;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.MeasurementStatus;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Metric;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.Records;
import jp.co.ha.business.aihealth.dto.AiHealthGenerationResult.Error;
import jp.co.ha.business.aihealth.service.AiHealthConsentService;
import jp.co.ha.business.aihealth.service.AiHealthGenerationService;
import jp.co.ha.business.aihealth.service.AiHealthPromptBuilder;
import jp.co.ha.business.aihealth.service.AiHealthResponseValidator;
import jp.co.ha.business.aihealth.service.AiHealthSettlementService;
import jp.co.ha.business.aihealth.service.AiHealthSettlementService.Result;
import jp.co.ha.business.aihealth.service.AiHealthUsagePolicy;
import jp.co.ha.business.aihealth.service.AiHealthUsageService;
import jp.co.ha.business.aihealth.service.AiHealthUsageService.Authorization;
import jp.co.ha.business.aihealth.service.AiHealthUsageService.Permission;
import jp.co.ha.common.aws.BedrockClient;
import jp.co.ha.common.aws.BedrockProperties;
import jp.co.ha.business.exception.AiHealthLimitException;
import jp.co.ha.common.aws.BedrockResponse;
import jp.co.ha.db.condition.AiHealthAttempt;
import jp.co.ha.db.entity.AiHealthAnalysis;
import jp.co.ha.db.entity.AiHealthAnalysisMonth;
import jp.co.ha.db.mapper.AiHealthAnalysisDayMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisJobMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisMonthMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisSlotMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisUsageMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisUserDayMapper;

/**
 * 専用MySQLを共有する別々のSpringコンテキストから同意・予約・精算を競合させる。
 *
 * @version 1.0.0
 */
@Tag("integration")
public class AiHealthUsageMySqlTest {

    /** 受付直後に月が変わる検証時刻 */
    private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 31, 23, 59, 45);
    /** 日本の利用日 */
    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");
    /** 照合済みの料金版 */
    private static final String VERSION = "tokyo-20261229";
    /** 実通信は行わず設定と応答だけを用意する */
    private static final String MODEL = "amazon.nova-lite-v1:0";
    /** 入力3000、出力1000の上限額 */
    private static final BigDecimal MAX = new BigDecimal("0.000504000000");
    /** 入力1500、出力500の精算額 */
    private static final BigDecimal COST = new BigDecimal("0.000252000000");
    /** 両タスクに共通の判定時刻 */
    private final Clock clock = mock(Clock.class);
    /** 取引が終了したことを確認して、課金済みの不正回答を返す通信モック */
    private final BedrockClient client = mock(BedrockClient.class);

    /** 開発用DBへの接続なしで両タスクのコミット結果を検査する。 */
    @Test
    void sharesQuotaAcrossTasks() {
        when(clock.getZone()).thenReturn(TOKYO);
        when(clock.instant()).thenReturn(NOW.minusDays(2).atZone(TOKYO).toInstant());
        try (var mysql = new MySQLContainer("mysql:9.7.4.1-work3g.1")) {
            mysql.start();
            var source = new DriverManagerDataSource(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword());
            Flyway.configure().dataSource(source).load().migrate();
            var jdbc = new JdbcTemplate(source);
            for (long id = 7; id <= 12; id++) {
                jdbc.update("""
                        INSERT INTO DASHBOARD_USER_INFO (SEQ_USER_ID, PASSWORD, MAIL_ADDRESS,
                            PASSWORD_EXPIRE, REG_DATE, UPDATE_DATE) VALUES (?, 'fixture', ?, '2099-01-01', NOW(), NOW())
                        """, id, id + "@example.invalid");
            }
            var runner = DashboardUserTransactionTest.userTransactionRunner(clock)
                    .withInitializer(new ConfigDataApplicationContextInitializer())
                    .withPropertyValues("spring.config.location=classpath:/common.yml", "aws.bedrock.enabled=true",
                            "aws.bedrock.stubflag=false", "ai-health.usage.batch-limit=1",
                            "aws.bedrock.model-id=" + MODEL, "ai-health.input-bound.model-id=" + MODEL,
                            "ai-health.input-bound.prompt-version=advice-v1", "ai-health.input-bound.overhead-tokens=64",
                            "spring.datasource.url=" + mysql.getJdbcUrl(), "spring.datasource.username=" + mysql.getUsername(),
                            "spring.datasource.password=" + mysql.getPassword())
                    .withBean(BedrockClient.class, () -> client)
                    .withBean(AiHealthPromptBuilder.class).withBean(AiHealthResponseValidator.class)
                    .withBean(AiHealthGenerationService.class)
                    .withBean(BedrockProperties.class,
                            () -> new BedrockProperties(3000, 25000, 30000, 35000, 1, 1000, MODEL, null))
                    .withBean(AiHealthConsentService.class)
                    .withBean(AiHealthUsagePolicy.class).withBean(AiHealthUsageService.class);
            runner.run(first -> runner.run(second -> {
                verifyCompetition(first, second, jdbc);
                verifySchedule(first, second);
                verifyRollover(first, second);
            }));
        }
    }

    /**
     * 初回同意、全体の残り1回、同一試行の送信と精算はそれぞれ一方だけが成功する。
     *
     * @param first
     *     一つ目のタスク
     * @param second
     *     二つ目のタスク
     * @param jdbc
     *     境界値の準備
     * @throws Exception
     *     並列試験の異常
     */
    private void verifyCompetition(AssertableApplicationContext first, AssertableApplicationContext second,
            JdbcTemplate jdbc) throws Exception {
        var consent = first.getBean(AiHealthConsentService.class);
        var otherConsent = second.getBean(AiHealthConsentService.class);
        assertFalse(consent.find(7).active());
        race(() -> consent.agree(7, "v1", 0), () -> otherConsent.agree(7, "v1", 0),
                IllegalStateException.class, "同意文面と利用状態を再確認してください");
        assertEquals(NOW.minusDays(2), consent.find(7).consentedAt());
        assertFalse(consent.find(7).scheduled());
        for (long id = 8; id <= 12; id++) {
            consent.agree(id, "v1", 0);
        }
        var day = NOW.toLocalDate().minusDays(2);
        var month = day.withDayOfMonth(1);
        var months = first.getBean(AiHealthAnalysisMonthMapper.class);
        var days = first.getBean(AiHealthAnalysisDayMapper.class);
        var users = first.getBean(AiHealthAnalysisUserDayMapper.class);
        var usage = first.getBean(AiHealthAnalysisUsageMapper.class);
        var slots = first.getBean(AiHealthAnalysisSlotMapper.class);
        var left = first.getBean(AiHealthUsageService.class);
        var right = second.getBean(AiHealthUsageService.class);
        var a = create(first, 7, false);
        var b = create(second, 8, false);
        assertThrows(IllegalStateException.class, () -> left.reserve(a, 1, 1, null));
        assertEquals(1, months.insert(new AiHealthAnalysisMonth(month, BigDecimal.ONE,
                BigDecimal.ZERO, BigDecimal.ZERO, VERSION, true)));
        days.ensure(day, month);
        jdbc.update("UPDATE AI_HEALTH_ANALYSIS_DAY SET USED_COUNT = 99 WHERE USAGE_DATE = ?", day);
        for (long id : List.of(7L, 8L)) {
            users.ensure(id, day);
            jdbc.update("UPDATE AI_HEALTH_ANALYSIS_USER_DAY SET USED_COUNT = 4 WHERE SEQ_USER_ID = ?", id);
        }
        race(() -> left.reserve(a, 3000, 1000, null), () -> right.reserve(b, 3000, 1000, null),
                AiHealthLimitException.class, "利用枠または試行の更新条件が一致しません");
        var winner = usage.find(a) != null ? a : b;
        var loser = winner == a ? b : a;
        assertNull(usage.find(loser));
        assertEquals(MAX, months.lock(month).reservedUsd());
        assertEquals(1, days.find(day).reservedCount());
        assertEquals(1, users.find(winner.seqUserId(), day).reservedCount());
        assertEquals(0, users.find(loser.seqUserId(), day).reservedCount());
        long generation = slots.lock(1).generation();
        assertThrows(IllegalStateException.class, () -> right.reserve(winner, 1, 1, null));
        var generator = first.getBean(AiHealthGenerationService.class);
        var prompt = generator.prepare(measurements()).prompt();
        var authorized = new AtomicReference<Authorization>();
        race(() -> authorized.set(left.authorize(winner, generation, prompt)),
                () -> authorized.set(right.authorize(winner, generation, prompt)),
                IllegalStateException.class, "送信可能な予約がありません");
        assertEquals(Permission.SEND, authorized.get().permission());
        var transaction = new TransactionTemplate(first.getBean(PlatformTransactionManager.class));
        assertThrows(IllegalTransactionStateException.class, () -> transaction.executeWithoutResult(
                status -> generator.generate(authorized.get())));
        verifyNoInteractions(client);
        when(client.converse(any())).thenAnswer(call -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            return new BedrockResponse(List.of(new BedrockResponse.Block("TEXT", "{}")), "end_turn",
                    1500, 500, 2000, "fixture", false);
        });
        var rejected = generator.generate(authorized.get());
        assertEquals(Error.INVALID_FORMAT, rejected.error());
        assertNull(rejected.advice());
        var response = rejected.usage();
        assertTrue(response.blocks().isEmpty());
        assertEquals(Error.NOT_AUTHORIZED, generator.generate(authorized.get()).error());
        verify(client).converse(any());
        var billing = first.getBean(AiHealthSettlementService.class);
        var otherBilling = second.getBean(AiHealthSettlementService.class);
        race(() -> billing.settle(winner, response, false, BigDecimal.ZERO),
                () -> otherBilling.settle(winner, response, false, BigDecimal.ZERO),
                IllegalStateException.class, "利用枠または試行の更新条件が一致しません");
        assertEquals(COST, months.lock(month).spentUsd());
        assertEquals(0, months.lock(month).reservedUsd().signum());
        assertEquals(100, days.find(day).usedCount());
        assertEquals(5, users.find(winner.seqUserId(), day).usedCount());
        assertEquals("DISCARDED", usage.find(winner).outcome());
        assertFalse(assertThrows(AiHealthLimitException.class, () -> right.reserve(loser, 1, 1, null)).monthly());
        // 全体に空きがある別の利用日でも手動だけに本人上限を適用する。
        when(clock.instant()).thenReturn(NOW.minusDays(1).atZone(TOKYO).toInstant());
        var nextDay = day.plusDays(1);
        days.ensure(nextDay, month);
        users.ensure(loser.seqUserId(), nextDay);
        jdbc.update("UPDATE AI_HEALTH_ANALYSIS_USER_DAY SET USED_COUNT = 5 WHERE SEQ_USER_ID = ? AND USAGE_DATE = ?",
                loser.seqUserId(), nextDay);
        assertFalse(assertThrows(AiHealthLimitException.class, () -> left.reserve(loser, 1, 1, null)).monthly());
        assertEquals(0, days.find(nextDay).reservedCount());
        assertEquals(0, months.lock(month).reservedUsd().signum());
        assertEquals(1, months.changePolicy(month, VERSION, VERSION, COST.add(MAX), true));
    }

    /**
     * 定期の世代変更で古い予約を取り消し、1起動上限と未送信の回数返却を確認する。
     *
     * @param first
     *     予約側
     * @param second
     *     設定変更側
     */
    private void verifySchedule(AssertableApplicationContext first, AssertableApplicationContext second) {
        var consent = second.getBean(AiHealthConsentService.class);
        var service = first.getBean(AiHealthUsageService.class);
        var jobs = first.getBean(AiHealthAnalysisJobMapper.class);
        var usage = first.getBean(AiHealthAnalysisUsageMapper.class);
        var date = NOW.toLocalDate().plusDays(1);
        var resumedAt = NOW.minusMinutes(3);
        assertEquals(1, jobs.insert("WEEKLY", date, "first", resumedAt));
        var job = jobs.lock("WEEKLY", date);
        consent.changeSchedule(9, 1, 1, true);
        consent.changeSchedule(10, 1, 1, true);
        var a = create(first, 9, true);
        var b = create(first, 10, true);
        long generation = service.reserve(a, 3000, 1000, job);
        assertNull(first.getBean(AiHealthAnalysisUserDayMapper.class).find(9, NOW.toLocalDate().minusDays(1)));
        consent.changeSchedule(9, 1, 2, false);
        consent.changeSchedule(9, 1, 3, true);
        assertEquals(Permission.CANCELLED, service.authorize(a, generation));
        assertEquals("RELEASED", usage.find(a).usageStatus());
        assertThrows(IllegalStateException.class, () -> service.reserve(b, 1, 1, job));
        assertEquals(1, jobs.lock("WEEKLY", date).processedCount());
        when(clock.instant()).thenReturn(resumedAt.atZone(TOKYO).toInstant());
        assertEquals(1, jobs.resume("WEEKLY", date, "next", 1, resumedAt, NOW.plusMinutes(10)));
        assertEquals(0, jobs.lock("WEEKLY", date).processedCount());
        assertThrows(IllegalStateException.class, () -> service.reserve(b, 1, 1, job));
        long next = service.reserve(b, 1, 1, jobs.lock("WEEKLY", date));
        consent.stop(10, 1);
        assertNotNull(consent.find(10).stoppedAt());
        consent.agree(10, "v1", 2);
        assertFalse(consent.find(10).scheduled());
        assertEquals(Permission.CANCELLED, service.authorize(b, next));
        assertEquals("RELEASED", usage.find(b).usageStatus());
    }

    /**
     * 未送信の月越しは新しい試行で再予約する。送信済みは保留後も元の月と単価で精算する。
     *
     * @param first
     *     予約側
     * @param second
     *     再照合側
     */
    private void verifyRollover(AssertableApplicationContext first, AssertableApplicationContext second) {
        var service = first.getBean(AiHealthUsageService.class);
        var analyses = first.getBean(AiHealthAnalysisMapper.class);
        var usage = first.getBean(AiHealthAnalysisUsageMapper.class);
        var months = first.getBean(AiHealthAnalysisMonthMapper.class);
        var billing = second.getBean(AiHealthSettlementService.class);
        var month = NOW.toLocalDate().withDayOfMonth(1);
        var a = create(first, 11, false);
        var b = create(first, 12, false);
        var tx = new TransactionTemplate(first.getBean(PlatformTransactionManager.class));
        tx.executeWithoutResult(status -> {
            service.reserve(a, 1, 1, null);
            status.setRollbackOnly();
        });
        assertNull(usage.find(a));
        long generation = service.reserve(a, 1, 1, null);
        assertEquals(Permission.SEND, service.authorize(a, generation));
        assertEquals(Result.UNKNOWN, billing.hold(a, "fixture"));
        assertThrows(IllegalStateException.class, () -> billing.release(a));
        assertEquals(MAX, months.lock(month).reservedUsd());
        when(clock.instant()).thenReturn(NOW.atZone(TOKYO).toInstant());
        assertTrue(assertThrows(AiHealthLimitException.class, () -> service.reserve(b, 1, 1, null)).monthly());
        assertEquals(1, months.changePolicy(month, VERSION, VERSION, BigDecimal.ONE, true));
        long other = service.reserve(b, 1, 1, null);
        assertEquals(MAX.add(MAX), months.lock(month).reservedUsd());
        var midnight = NOW.plusSeconds(15);
        when(clock.instant()).thenReturn(midnight.atZone(TOKYO).toInstant());
        assertEquals(Permission.REBOOK, service.authorize(b, other));
        assertEquals("RELEASED", usage.find(b).usageStatus());
        assertEquals(MAX, months.lock(month).reservedUsd());
        assertEquals(1, analyses.recordFailure(b, "PROCESSING", "SKIPPED", "REBOOK", midnight, midnight.plusDays(1)));
        assertEquals(1, analyses.retry(analysis(12, false), b.analysisId(), 1));
        var retry = new AiHealthAttempt(12, b.analysisId(), 2);
        var nextMonth = month.plusMonths(1);
        assertEquals(1, months.insert(new AiHealthAnalysisMonth(nextMonth, BigDecimal.ONE, BigDecimal.ZERO,
                BigDecimal.ZERO, VERSION, true)));
        long next = service.reserve(retry, 3000, 1000, null);
        assertEquals(nextMonth, usage.find(retry).usageDate());
        assertEquals(1, months.changePolicy(month, VERSION, "revised", BigDecimal.ONE, true));
        var result = new BedrockResponse(List.of(), "end_turn", 1500, 500, 2000, null, false);
        assertEquals(Result.SETTLED, billing.settle(a, result, true, BigDecimal.ZERO));
        assertEquals("fixture", usage.find(a).requestId());
        assertEquals(VERSION, usage.find(a).priceVersion());
        assertEquals(COST.add(COST), months.lock(month).spentUsd());
        assertEquals(MAX, months.lock(nextMonth).reservedUsd());
        assertEquals(Permission.SEND, service.authorize(retry, next));
        assertEquals(Result.OVERRUN, billing.settle(retry, result, true, BigDecimal.ONE));
        assertFalse(months.lock(nextMonth).reconciled());
        assertEquals(COST.add(BigDecimal.ONE), months.lock(nextMonth).spentUsd());
    }

    /**
     * 分析本体を登録し現行試行を返す。
     *
     * @param context
     *     専用DBのコンテキスト
     * @param seqUserId
     *     架空の一般利用者ID
     * @param scheduled
     *     定期かどうか
     * @return 本人と試行
     */
    private AiHealthAttempt create(AssertableApplicationContext context, long seqUserId, boolean scheduled) {
        var row = analysis(seqUserId, scheduled);
        assertEquals(1, context.getBean(AiHealthAnalysisMapper.class).insert(row));
        return new AiHealthAttempt(seqUserId, row.getAnalysisId(), 1);
    }

    /**
     * テスト用の同意世代に合わせて本体の受付条件を作る。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param scheduled
     *     定期かどうか
     * @return 分析の受付条件
     */
    private AiHealthAnalysis analysis(long seqUserId, boolean scheduled) {
        var day = NOW.toLocalDate();
        return new AiHealthAnalysis(seqUserId, "WEEKLY", scheduled ? "SCHEDULED" : "MANUAL",
                day.minusDays(6), day, "a".repeat(64), MODEL, "ap-northeast-1", "advice-v1", false,
                1, scheduled ? 2L : null, NOW.minusDays(2), NOW.plusMinutes(5));
    }

    /**
     * 許可と精算の間で使う架空の単日測定を用意する。
     *
     * @return 一週間の集計
     */
    private AiHealthAnalysisInput measurements() {
        var records = new Records(1, new BigDecimal("14.3"), 0, null);
        var none = new Records(0, BigDecimal.ZERO, 0, null);
        var value = BigDecimal.valueOf(60);
        var weight = new Metric(MeasurementStatus.SINGLE_DAY, 1, 0, value, value, null, null, value, value);
        return new AiHealthAnalysisInput(7, new Coverage(records, none, none, GoalTiming.NOT_SET),
                new Body(weight, null, null, null, null), null, null, null);
    }

    /**
     * 両タスクを同時に開始し、業務上の競合による拒否が一件だけであることを検証する。
     *
     * @param left
     *     一つ目の操作
     * @param right
     *     二つ目の操作
     * @param expectedType
     *     競合した操作が投げる例外の型
     * @param expected
     *     競合した側の拒否理由
     * @throws Exception
     *     待機期限超過や予期しない例外の場合
     */
    private void race(Runnable left, Runnable right, Class<? extends RuntimeException> expectedType,
            String expected) throws Exception {
        var barrier = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(task(barrier, left, expectedType, expected));
            var b = pool.submit(task(barrier, right, expectedType, expected));
            assertNotEquals(a.get(30, TimeUnit.SECONDS), b.get(30, TimeUnit.SECONDS));
        }
    }

    /**
     * 競合以外の失敗は呼出元に伝える。
     *
     * @param barrier
     *     同時開始用の待機点
     * @param action
     *     検証操作
     * @param expectedType
     *     競合した操作が投げる例外の型
     * @param expected
     *     想定する拒否理由
     * @return 正常終了ならtrueを返す処理
     */
    private Callable<Boolean> task(CyclicBarrier barrier, Runnable action, Class<? extends RuntimeException> expectedType,
            String expected) {
        return () -> {
            barrier.await(10, TimeUnit.SECONDS);
            try {
                action.run();
                return true;
            } catch (IllegalStateException | AiHealthLimitException e) {
                assertInstanceOf(expectedType, e);
                assertEquals(expected, e.getMessage());
                return false;
            }
        };
    }
}
