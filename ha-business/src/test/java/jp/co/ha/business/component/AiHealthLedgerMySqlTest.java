package jp.co.ha.business.component;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.mysql.MySQLContainer;

import jp.co.ha.business.db.crud.AiHealthLedgerService;
import jp.co.ha.business.exception.AiHealthLimitException;
import jp.co.ha.db.condition.AiHealthAttempt;
import jp.co.ha.db.condition.AiHealthReservation;
import jp.co.ha.db.condition.AiHealthSettlement;
import jp.co.ha.db.entity.AiHealthAnalysis;
import jp.co.ha.db.entity.AiHealthAnalysisJob;
import jp.co.ha.db.entity.AiHealthAnalysisMonth;
import jp.co.ha.db.mapper.AiHealthAnalysisConsentMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisDayMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisJobMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisMonthMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisSlotMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisUsageMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisUserDayMapper;

/**
 * 専用MySQLとSpringの取引で、試行の二重計上防止と親子の削除順を確認する。
 *
 * @version 1.0.0
 */
@Tag("integration")
public class AiHealthLedgerMySqlTest {

    /** 月をまたぐ送信の受付時点 */
    private static final LocalDateTime NOW = LocalDateTime.of(2024, 2, 29, 23, 59, 50);
    /** 受付時の利用日 */
    private static final LocalDate DAY = NOW.toLocalDate();
    /** 月次枠のキー */
    private static final LocalDate MONTH = DAY.withDayOfMonth(1);
    /** 極小額の予約 */
    private static final BigDecimal MAX = new BigDecimal("0.000000000010");
    /** 実行後の最小単位の精算額 */
    private static final BigDecimal COST = new BigDecimal("0.000000000001");
    /** 照合後に復元する検証済み回答の代替 */
    private static final String RESULT = """
            {"summary":"概要","bodyAnalysis":"確認","goalAnalysis":null,"exerciseAnalysis":null,
             "nutritionAnalysis":null,"recommendations":["提案"],"precautions":[],"insufficientData":[]}
            """;

    /** 旧版・上限・枠競合の取引を取り消し、照合と削除を元の月で一度だけ行う。 */
    @Test
    void accountsForEachAttemptOnce() {
        try (var mysql = new MySQLContainer("mysql:9.7.4.1-work3g.1")) {
            mysql.start();
            var source = new DriverManagerDataSource(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword());
            Flyway.configure().dataSource(source).load().migrate();
            var jdbc = new JdbcTemplate(source);
            for (var id : List.of(7L, 8L)) {
                jdbc.update("""
                        INSERT INTO DASHBOARD_USER_INFO (SEQ_USER_ID, PASSWORD, MAIL_ADDRESS,
                            PASSWORD_EXPIRE, REG_DATE, UPDATE_DATE) VALUES (?, 'fixture', ?, '2099-01-01', NOW(), NOW())
                        """, id, id + "@example.invalid");
            }
            DashboardUserTransactionTest.userTransactionRunner()
                    .withPropertyValues("spring.datasource.url=" + mysql.getJdbcUrl(),
                            "spring.datasource.username=" + mysql.getUsername(),
                            "spring.datasource.password=" + mysql.getPassword())
                    .run(context -> verifyLedger(context, jdbc));
        }
    }

    /**
     * 手動と定期が同じ枠を取り合う。明細の登録後に競合しても枠の増分を残さない。
     *
     * @param context
     *     専用DBのSpringコンテキスト
     * @param jdbc
     *     検証用の接続
     */
    private void verifyLedger(AssertableApplicationContext context, JdbcTemplate jdbc) {
        var tx = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
        var ledger = context.getBean(AiHealthLedgerService.class);
        var consent = context.getBean(AiHealthAnalysisConsentMapper.class);
        var analysis = context.getBean(AiHealthAnalysisMapper.class);
        var months = context.getBean(AiHealthAnalysisMonthMapper.class);
        var days = context.getBean(AiHealthAnalysisDayMapper.class);
        var users = context.getBean(AiHealthAnalysisUserDayMapper.class);
        var slots = context.getBean(AiHealthAnalysisSlotMapper.class);
        var usage = context.getBean(AiHealthAnalysisUsageMapper.class);
        var jobs = context.getBean(AiHealthAnalysisJobMapper.class);
        assertEquals(1, consent.insert(7, "v1", NOW));
        assertEquals(1, consent.insert(8, "v1", NOW));
        assertEquals(1, consent.changeSchedule(8, 1, 1, true));
        assertEquals(1, jobs.insert("WEEKLY", DAY.plusDays(1), "run", NOW.plusMinutes(5)));
        var manual = new AiHealthAnalysis(7, "WEEKLY", "MANUAL", DAY.minusDays(6), DAY,
                "a".repeat(64), "model", "route", "v1", false, 1, null, NOW, NOW.plusMinutes(2));
        var scheduled = new AiHealthAnalysis(8, "WEEKLY", "SCHEDULED", DAY.minusDays(6), DAY,
                "b".repeat(64), "model", "route", "v1", false, 1, 2L, NOW, NOW.plusMinutes(2));
        assertEquals(1, analysis.insert(manual));
        assertEquals(1, analysis.insert(scheduled));
        var first = new AiHealthAttempt(7, manual.getAnalysisId(), 1);
        var other = new AiHealthAttempt(8, scheduled.getAnalysisId(), 1);
        var manualRate = new AiHealthReservation(DAY, "v1", COST, MAX, MAX, NOW, NOW.plusMinutes(1), null);
        var jobRate = new AiHealthReservation(DAY, "v1", COST, MAX, MAX, NOW, NOW.plusMinutes(1), DAY.plusDays(1));
        assertThrows(IllegalTransactionStateException.class, () -> ledger.reserve(first, manualRate, 1, 1, 1));
        var budget = MAX.add(MAX);
        months.insert(new AiHealthAnalysisMonth(MONTH, budget, BigDecimal.ZERO, BigDecimal.ZERO, "v1", false));
        assertThrows(IllegalStateException.class,
                () -> tx.executeWithoutResult(s -> ledger.reserve(first, manualRate, 1, 1, 1)));
        assertEquals(1, months.changePolicy(MONTH, "v1", "v1", budget, true));
        assertFalse(assertThrows(AiHealthLimitException.class,
                () -> tx.executeWithoutResult(s -> ledger.reserve(first, manualRate, 1, 0, 1))).monthly());
        assertNull(days.find(DAY));
        assertNull(users.find(7, DAY));
        tx.executeWithoutResult(s -> assertEquals(1L, ledger.reserve(first, manualRate, 1, 1, 1)));
        for (int limit : List.of(1, 2)) {
            // 日次上限と、日次枠が残っていても通信枠を取得できない場合を区別する。
            var expected = limit == 1 ? AiHealthLimitException.class : IllegalStateException.class;
            assertThrows(expected,
                    () -> tx.executeWithoutResult(s -> ledger.reserve(other, jobRate, limit, 1, 1)));
            assertEquals(MAX, months.lock(MONTH).reservedUsd());
            assertEquals(1, days.find(DAY).reservedCount());
            assertNull(usage.find(other));
        }
        assertNull(usage.find(new AiHealthAttempt(8, first.analysisId(), 1)));
        assertFalse(usage.authorize(first, "v1", 1, 1, NOW.plusSeconds(10), NOW.plusMinutes(2)));
        assertFalse(usage.authorize(first, "v2", 1, 1, NOW, NOW.plusMinutes(1)));
        assertTrue(usage.authorize(first, "v1", 1, 1, NOW, NOW.plusSeconds(30)));
        assertFalse(usage.authorize(first, "v1", 1, 1, NOW, NOW.plusSeconds(30)));
        assertEquals(1, usage.hold(first, "fixture", "TIMEOUT"));
        assertEquals(1, analysis.recordFailure(first, "PROCESSING", "UNKNOWN", "TIMEOUT", NOW, NOW.plusDays(1)));
        assertThrows(IllegalStateException.class, () -> tx.executeWithoutResult(s -> ledger.release(first, "CANCEL")));
        assertEquals(0, slots.release(1, 1, first, NOW));
        assertEquals(0, usage.deleteExpired(7, DAY));
        assertEquals(0, days.deleteExpired(DAY));
        assertEquals(0, users.deleteExpired(7, DAY));
        assertEquals(0, months.deleteExpired(MONTH));
        assertEquals(MAX, usage.summarizeSystem(DAY, DAY).reservedUsd());
        assertNull(usage.summarizeUser(7, DAY, DAY).inputTokens());
        assertEquals(1, slots.release(1, 1, first, NOW.plusSeconds(30)));
        assertEquals(MAX, months.lock(MONTH).reservedUsd());
        tx.executeWithoutResult(s -> assertEquals(2L, ledger.reserve(other, jobRate, 2, 1, 1)));
        assertNull(users.find(8, DAY));
        assertEquals(0, slots.release(1, 1, first, NOW.plusDays(1)));
        assertEquals(2, usage.summarizeSystem(DAY, DAY).count());
        assertEquals(1, usage.summarizeUser(7, DAY, DAY).count());
        assertEquals(1, consent.stop(8, 1, NOW));
        assertFalse(usage.authorize(other, "v1", 1, 2, NOW, NOW.plusMinutes(2)));
        tx.executeWithoutResult(s -> {
            ledger.release(other, "STOPPED");
            assertEquals(0, usage.deleteExpired(8, DAY));
            assertEquals(1, slots.release(1, 2, other, NOW));
            assertEquals(1, analysis.recordFailure(other, "PROCESSING", "SKIPPED", "STOPPED", NOW, NOW.plusDays(1)));
        });
        assertEquals(1, months.changePolicy(MONTH, "v1", "v2", budget, true));
        assertEquals(0, months.reserve(MONTH, "v1", MAX));
        assertEquals(1, days.find(DAY).reservedCount());
        assertEquals(0, days.find(DAY).usedCount());
        var settlement = new AiHealthSettlement(COST, 1, 2, 3, "RECOVERED", null);
        assertEquals(0, analysis.succeed(first, "UNKNOWN", RESULT, NOW.plusMinutes(1), NOW.plusDays(1)));
        tx.executeWithoutResult(s -> {
            ledger.settle(first, settlement);
            assertEquals(1, analysis.succeed(first, "UNKNOWN", RESULT, NOW.plusMinutes(1), NOW.plusDays(1)));
        });
        var detail = analysis.findDetail(7, first.analysisId(), false, NOW.plusMinutes(1));
        assertEquals(detail, analysis.findLatest(7, false, "v1", NOW.plusMinutes(1)));
        assertEquals(COST, detail.settledUsd());
        assertEquals(3, detail.totalTokens());
        assertEquals(0, usage.deleteExpired(7, DAY));
        assertThrows(IllegalStateException.class, () -> tx.executeWithoutResult(s -> ledger.settle(first, settlement)));
        assertEquals("fixture", usage.find(first).requestId());
        assertEquals("v1", usage.find(first).priceVersion());
        assertEquals(3, usage.find(first).totalTokens());
        assertEquals(COST, usage.summarizeUser(7, DAY, DAY).spentUsd());
        assertEquals(0, usage.summarizeSystem(DAY.plusDays(1), DAY.plusDays(1)).count());
        assertEquals(1, users.find(7, DAY).usedCount());
        assertEquals(0, users.find(7, DAY).reservedCount());
        assertEquals(1, days.find(DAY).usedCount());
        assertEquals(0, months.lock(MONTH).reservedUsd().signum());
        assertEquals(COST, months.lock(MONTH).spentUsd());
        assertEquals(1, analysis.invalidatePeriod(7, DAY, NOW.plusMinutes(1)));
        assertEquals(1, analysis.retry(manual, first.analysisId(), 1));
        assertEquals(1, analysis.recordFailure(new AiHealthAttempt(7, first.analysisId(), 2),
                "PROCESSING", "SKIPPED", "STOPPED", NOW, NOW.plusDays(1)));
        assertEquals(COST, usage.find(first).settledUsd());
        verifyPurge(context, jdbc, first);
    }

    /**
     * 退会時は所有者への参照を先に外す。利用明細を消しても匿名の月次合計を失わない。
     *
     * @param context
     *     専用DBのSpringコンテキスト
     * @param jdbc
     *     検証用の接続
     * @param first
     *     精算済みの試行
     */
    private void verifyPurge(AssertableApplicationContext context, JdbcTemplate jdbc, AiHealthAttempt first) {
        var consent = context.getBean(AiHealthAnalysisConsentMapper.class);
        var analysis = context.getBean(AiHealthAnalysisMapper.class);
        var usage = context.getBean(AiHealthAnalysisUsageMapper.class);
        var months = context.getBean(AiHealthAnalysisMonthMapper.class);
        var jobs = context.getBean(AiHealthAnalysisJobMapper.class);
        assertEquals(0, analysis.eraseWithdrawn(7, NOW));
        assertEquals(0, consent.deleteWithdrawn(7));
        assertEquals(1, jdbc.update("UPDATE DASHBOARD_USER_INFO SET DELETE_FLAG = TRUE WHERE SEQ_USER_ID = 7"));
        assertNull(analysis.findState(7, first.analysisId()));
        assertNull(consent.find(7));
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("DELETE FROM DASHBOARD_USER_INFO WHERE SEQ_USER_ID = 7"));
        assertEquals(1, consent.stop(7, 1, NOW));
        assertEquals(1, analysis.eraseWithdrawn(7, NOW));
        assertEquals(0, jdbc.queryForObject("""
                SELECT COUNT(INPUT_DIGEST) FROM AI_HEALTH_ANALYSIS WHERE SEQ_USER_ID = 7
                """, Integer.class));
        assertEquals(0, analysis.deleteExpired(7, NOW));
        assertEquals(1, usage.deleteExpired(7, DAY.minusYears(1)));
        assertEquals(1, analysis.deleteExpired(7, NOW));
        assertEquals(1, context.getBean(AiHealthAnalysisUserDayMapper.class).deleteExpired(7, DAY));
        assertEquals(1, consent.deleteWithdrawn(7));
        assertEquals(1, jdbc.update("DELETE FROM DASHBOARD_USER_INFO WHERE SEQ_USER_ID = 7"));
        assertEquals(COST, months.lock(MONTH).spentUsd());
        assertEquals(1, jobs.saveProgress(new AiHealthAnalysisJob("WEEKLY", DAY.plusDays(1), "run",
                1, null, 1, "COMPLETED"), NOW));
        assertEquals(0, jobs.deleteExpired(DAY.plusDays(1)));
        assertEquals(1, usage.deleteExpired(8, DAY));
        assertEquals(1, jobs.deleteExpired(DAY.plusDays(1)));
        assertEquals(1, context.getBean(AiHealthAnalysisDayMapper.class).deleteExpired(DAY));
        assertEquals(1, months.deleteExpired(MONTH));
    }
}
