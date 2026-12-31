package jp.co.ha.db.mapper;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.exceptions.PersistenceException;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.mysql.MySQLContainer;

import jp.co.ha.db.condition.AiHealthAttempt;
import jp.co.ha.db.condition.AiHealthHistoryCondition;
import jp.co.ha.db.condition.AiHealthReservation;
import jp.co.ha.db.dto.AiHealthScheduledCandidate;
import jp.co.ha.db.entity.AiHealthAnalysis;
import jp.co.ha.db.entity.AiHealthAnalysisJob;
import jp.co.ha.db.entity.AiHealthAnalysisMonth;

/**
 * 専用MySQLで本人限定の分析、世代競合、期限と利用枠の制約を確認する。
 *
 * @version 1.0.0
 */
@Tag("integration")
public class AiHealthAnalysisMySqlTest {

    /** 月末かつ閏日の判定日時 */
    private static final LocalDateTime NOW = LocalDateTime.of(2024, 2, 29, 23, 59);
    /** 手動分析の対象終了日 */
    private static final LocalDate DAY = NOW.toLocalDate();
    /** 形式だけを検査する架空の回答 */
    private static final String RESULT = """
            {"summary":"概要","bodyAnalysis":"確認","goalAnalysis":null,"exerciseAnalysis":null,
             "nutritionAnalysis":null,"recommendations":["提案"],"precautions":[],"insufficientData":[]}
            """;
    /** 開発DBから独立したMySQL */
    private static final MySQLContainer mysql = new MySQLContainer("mysql:9.7.4.1-work3g.1");
    /** 競合試験で独立した接続を作るファクトリ */
    private static SqlSessionFactory factory;
    /** 試験ごとの取引 */
    private SqlSession session;
    /** 本体の操作 */
    private AiHealthAnalysisMapper analysis;
    /** 同意の操作 */
    private AiHealthAnalysisConsentMapper consent;

    /** 新規スキーマに全移行を適用し、並行試験でも共有する架空の利用者を登録する。 */
    @BeforeAll
    static void start() {
        mysql.start();
        var source = new UnpooledDataSource(mysql.getDriverClassName(), mysql.getJdbcUrl(),
                mysql.getUsername(), mysql.getPassword());
        Flyway.configure().dataSource(source).load().migrate();
        var config = new Configuration(new Environment("test", new JdbcTransactionFactory(), source));
        config.addMappers("jp.co.ha.db.mapper");
        factory = new SqlSessionFactoryBuilder().build(config);
        var jdbc = new JdbcTemplate(source);
        for (long id : List.of(7L, 8L, 9L)) {
            jdbc.update("""
                    INSERT INTO DASHBOARD_USER_INFO (SEQ_USER_ID, PASSWORD, MAIL_ADDRESS, PASSWORD_EXPIRE,
                        REG_DATE, UPDATE_DATE) VALUES (?, 'fixture', ?, '2099-01-01', NOW(), NOW())
                    """, id, id + "@example.invalid");
        }
        jdbc.update("""
                INSERT INTO AI_HEALTH_ANALYSIS_CONSENT (SEQ_USER_ID, CONSENTED, CONSENTED_AT, CONSENT_VERSION)
                VALUES (9, TRUE, NOW(), 'v1')
                """);
    }

    /** 専用DBの利用を終了する。 */
    @AfterAll
    static void stop() {
        mysql.stop();
    }

    /** 本人と別人の初回同意を準備する。 */
    @BeforeEach
    void setup() {
        session = factory.openSession(false);
        analysis = session.getMapper(AiHealthAnalysisMapper.class);
        consent = session.getMapper(AiHealthAnalysisConsentMapper.class);
        assertNull(consent.find(7));
        assertEquals(0, analysis.insert(request(7, "a", false, true)));
        assertEquals(1, consent.insert(7, "v1", NOW));
        assertEquals(1, consent.insert(8, "v1", NOW));
        assertFalse(consent.find(7).scheduled());
    }

    /** JDBCで用意したデータを含め試験ごとに取り消す。 */
    @AfterEach
    void rollback() {
        try (var current = session) {
            current.rollback(true);
        }
    }

    /**
     * 有効な記録のある同意者だけを抽出し、停止・再同意で旧世代を拒否する。
     *
     * @throws SQLException
     *     架空の健康記録を準備できない場合
     */
    @Test
    void checksConsentAndScheduleGenerations() throws SQLException {
        try (var statement = session.getConnection().prepareStatement("""
                INSERT INTO HEALTH_INFO (SEQ_USER_ID, HEIGHT, WEIGHT, BMI, STANDARD_WEIGHT, HEALTH_INFO_REG_DATE,
                    SEQ_BMI_RANGE_MT_ID, DELETE_FLAG, REG_DATE, UPDATE_DATE)
                VALUES (7, 1, 1, 1, 1, ?, 1, FALSE, NOW(), NOW()), (8, 1, 1, 1, 1, ?, 1, TRUE, NOW(), NOW())
                """)) {
            statement.setObject(1, NOW);
            statement.setObject(2, NOW);
            assertEquals(2, statement.executeUpdate());
        }
        assertEquals(1, consent.changeSchedule(7, 1, 1, true));
        assertEquals(1, consent.changeSchedule(8, 1, 1, true));
        assertEquals(0, consent.changeSchedule(7, 1, 1, false));
        assertTrue(consent.findScheduled("v2", NOW, NOW.plusDays(1), "WEEKLY", 10).isEmpty());
        assertTrue(consent.findScheduled("v1", NOW.minusDays(1), NOW, "WEEKLY", 10).isEmpty());
        assertEquals(List.of(new AiHealthScheduledCandidate(7, 1)),
                consent.findScheduled("v1", NOW, NOW.plusDays(1), "WEEKLY", 10));
        var row = request(7, "a", true, true);
        assertEquals(1, analysis.insert(row));
        assertEquals(1, consent.stop(7, 1, NOW));
        assertFalse(consent.lock(7).scheduled());
        assertEquals(1, consent.renew(7, 2, "v2", NOW));
        assertEquals(3, consent.find(7).consentGeneration());
        assertEquals(0, consent.stop(7, 1, NOW));
        assertEquals(0, analysis.succeed(new AiHealthAttempt(7, row.getAnalysisId(), 1),
                "PROCESSING", RESULT, NOW, NOW.plusDays(1)));
        assertTrue(consent.findScheduled("v1", NOW, NOW.plusDays(1), "WEEKLY", 10).isEmpty());
    }

    /** 同順位のページ境界、別所有者、異なるモード、保持期限ちょうどを確認する。 */
    @Test
    void limitsHistoryToActiveOwner() {
        var usage = session.getMapper(AiHealthAnalysisUsageMapper.class);
        long last = 0;
        for (int i = 0; i < 21; i++) {
            var row = new AiHealthAnalysis(7L, "WEEKLY", "MANUAL", DAY.minusDays(6), DAY,
                    "a".repeat(64), "model", "route", "v" + i, true, 1, null, NOW, NOW.plusMinutes(1));
            assertEquals(1, analysis.insert(row));
            last = row.getAnalysisId();
            var attempt = new AiHealthAttempt(7, last, 1);
            assertEquals(0, usage.reserve(attempt, reservation()));
            assertEquals(0, analysis.succeed(new AiHealthAttempt(8, last, 1),
                    "PROCESSING", RESULT, NOW, NOW.plusDays(1)));
            assertEquals(1, analysis.succeed(attempt, "PROCESSING", RESULT, NOW, NOW.plusDays(1)));
            assertEquals(0, analysis.retry(row, last, 1));
        }
        var page = new AiHealthHistoryCondition(7, true, NOW, null, null, null, 0, 20);
        assertEquals(21, analysis.countHistory(page));
        var first = analysis.findHistory(page);
        assertEquals(20, first.size());
        assertEquals(last, first.getFirst().analysisId());
        assertEquals("概要", first.getFirst().summary());
        assertEquals("a".repeat(64), first.getFirst().inputDigest());
        assertFalse(first.getFirst().toString().contains(first.getFirst().inputDigest()));
        var next = new AiHealthHistoryCondition(7, true, NOW, "WEEKLY", DAY, DAY, 20, 20);
        assertEquals(21, analysis.countHistory(next));
        var second = analysis.findHistory(next);
        assertEquals(1, second.size());
        assertTrue(second.getFirst().analysisId() < first.getLast().analysisId());
        var slice = new AiHealthHistoryCondition(7, true, NOW, null, null, null, 5, 2);
        assertEquals(first.subList(5, 7), analysis.findHistory(slice));
        assertEquals(0, analysis.countHistory(new AiHealthHistoryCondition(7, true, NOW, "MONTHLY", DAY, DAY, 0, 20)));
        assertTrue(analysis.findHistory(new AiHealthHistoryCondition(8, true, NOW, null, null, null, 0, 20)).isEmpty());
        assertNull(analysis.findLatest(7, false, "v1", NOW));
        assertNull(analysis.findLatest(7, true, "v2", NOW));
        assertNull(analysis.findDetail(8, last, true, NOW));
        assertNull(analysis.findDetail(7, last, false, NOW));
        assertNull(analysis.findState(8, last));
        assertEquals(last, analysis.findLatest(7, true, "v1", NOW).analysisId());
        assertEquals(0, analysis.findDetail(7, last, true, NOW).settledUsd().signum());
        assertEquals(1, consent.stop(7, 1, NOW));
        assertNull(analysis.findLatest(7, true, "v1", NOW));
        assertNotNull(analysis.findDetail(7, last, true, NOW));
        assertNull(analysis.findDetail(7, last, true, NOW.plusDays(1)));
        assertEquals(0, analysis.eraseExpired(NOW.plusDays(1).minusSeconds(1), 10));
        assertEquals(10, analysis.eraseExpired(NOW.plusDays(1), 10));
        assertEquals(0, analysis.deleteExpired(8, NOW.plusDays(1)));
        assertEquals(21, analysis.deleteExpired(7, NOW.plusDays(1)));
    }

    /** 同じ条件の手動と定期を識別し、失敗確定後の再試行だけが旧世代を置き換えられる。 */
    @Test
    void retriesWithoutRevivingAnOldResult() {
        consent.changeSchedule(7, 1, 1, true);
        var manual = request(7, "a", false, true);
        var scheduled = request(7, "a", true, true);
        assertEquals(1, analysis.insert(manual));
        long id = manual.getAnalysisId();
        var attempt = new AiHealthAttempt(7, id, 1);
        assertEquals(id, analysis.lockDuplicate(scheduled).analysisId());
        assertNull(analysis.lockDuplicate(request(7, "a", false, false)));
        assertThrows(PersistenceException.class, () -> analysis.insert(scheduled));
        assertThrows(PersistenceException.class, () -> analysis.insert(request(7, "b", false, true)));
        assertEquals(0, analysis.retry(scheduled, id, 1));
        assertEquals(0, analysis.recordFailure(new AiHealthAttempt(8, id, 1), "PROCESSING", "FAILED",
                "INVALID", NOW, NOW.plusDays(1)));
        assertThrows(PersistenceException.class, () -> analysis.succeed(attempt, "PROCESSING",
                "{}", NOW, NOW.plusDays(1)));
        assertThrows(PersistenceException.class, () -> analysis.succeed(attempt, "PROCESSING",
                RESULT.replace("概要", "x".repeat(201)), NOW, NOW.plusDays(1)));
        assertEquals(1, analysis.recordFailure(attempt, "PROCESSING", "UNKNOWN", "TIMEOUT", NOW, NOW.plusHours(1)));
        assertEquals(0, analysis.retry(scheduled, id, 1));
        assertEquals(id, analysis.findExpiredAttempts("UNKNOWN", NOW.plusHours(1), 5).getFirst().analysisId());
        assertEquals(1, analysis.recordFailure(attempt, "UNKNOWN", "FAILED", "INVALID", NOW, NOW.plusDays(1)));
        assertEquals(1, analysis.retry(scheduled, id, 1));
        assertEquals(0, analysis.succeed(attempt, "PROCESSING", RESULT, NOW, NOW.plusDays(1)));
        assertEquals(1, analysis.succeed(new AiHealthAttempt(7, id, 2), "PROCESSING", RESULT, NOW, NOW.plusDays(1)));
        assertEquals(0, analysis.invalidatePeriod(8, DAY, NOW));
        assertEquals(0, analysis.invalidatePeriod(7, DAY.minusDays(14), NOW));
        assertEquals(1, analysis.invalidatePeriod(7, DAY.minusDays(13), NOW));
        assertNull(analysis.findDetail(7, id, true, NOW));
        assertEquals(1, analysis.retry(manual, id, 2));
        assertEquals(3, analysis.findState(7, id).attemptNo());
        assertEquals(1, analysis.recordFailure(new AiHealthAttempt(7, id, 3), "PROCESSING", "SKIPPED",
                "STOPPED", NOW, NOW.plusDays(1)));
        assertEquals(1, analysis.retry(manual, id, 3));
    }

    /** 定期処理の所有権は区分・基準日単位とし、回収後の旧実行は更新できない。 */
    @Test
    void fencesExpiredJob() {
        var jobs = session.getMapper(AiHealthAnalysisJobMapper.class);
        assertEquals(1, jobs.insert("WEEKLY", DAY, "first", NOW));
        assertEquals(1, jobs.insert("MONTHLY", DAY, "month", NOW));
        assertEquals(0, jobs.resume("WEEKLY", DAY, "next", 1, NOW.minusSeconds(1), NOW.plusHours(1)));
        assertEquals(1, jobs.resume("WEEKLY", DAY, "next", 1, NOW, NOW.plusHours(1)));
        var resumed = jobs.lock("WEEKLY", DAY);
        assertEquals(0, jobs.releaseClaim(resumed, NOW));
        assertEquals(1, jobs.claim(resumed, NOW, 1));
        assertEquals(0, jobs.claim(resumed, NOW, 1));
        assertEquals(0, jobs.releaseClaim(resumed, NOW.plusHours(1)));
        assertEquals(1, jobs.releaseClaim(resumed, NOW));
        assertEquals(1, jobs.claim(resumed, NOW, 1));
        assertEquals(2, jobs.lock("WEEKLY", DAY).generation());
        assertEquals(0, jobs.saveProgress(new AiHealthAnalysisJob("WEEKLY", DAY, "first", 1, null, 5, "FAILED"), NOW));
        assertEquals(1, jobs.saveProgress(new AiHealthAnalysisJob("WEEKLY", DAY, "next", 2, null, 6, "COMPLETED"), NOW));
        assertEquals(1, jobs.deleteExpired(DAY));
        assertNotNull(jobs.lock("MONTHLY", DAY));
    }

    /**
     * 別接続の同時受付と最終予約枠の同時取得はそれぞれ一方だけが成功する。
     *
     * @throws Exception
     *     並行実行に失敗した場合
     */
    @Test
    void serializesDuplicateRequestsAndFinalBudget() throws Exception {
        var month = DAY.withDayOfMonth(1);
        var budget = new BigDecimal("0.000000000001");
        try (var seed = factory.openSession(true)) {
            seed.getMapper(AiHealthAnalysisMonthMapper.class).insert(
                    new AiHealthAnalysisMonth(month, budget, BigDecimal.ZERO, BigDecimal.ZERO, "v1", true));
        }
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var barrier = new CyclicBarrier(2);
            var one = executor.submit(() -> accept(barrier));
            var two = executor.submit(() -> accept(barrier));
            assertEquals(1, one.get(20, TimeUnit.SECONDS) + two.get(20, TimeUnit.SECONDS));
            var first = executor.submit(() -> reserveLast(barrier, month, budget));
            var second = executor.submit(() -> reserveLast(barrier, month, budget));
            assertEquals(1, first.get(20, TimeUnit.SECONDS) + second.get(20, TimeUnit.SECONDS));
        }
        assertEquals(budget, session.getMapper(AiHealthAnalysisMonthMapper.class).lock(month).reservedUsd());
    }

    /**
     * 同じ利用者・期間・入力を別取引で登録する。
     *
     * @param barrier
     *     開始タイミング
     * @return 登録成功件数
     * @throws Exception
     *     主キー以外の障害や待機失敗の場合
     */
    private int accept(CyclicBarrier barrier) throws Exception {
        try (var other = factory.openSession(false)) {
            var mapper = other.getMapper(AiHealthAnalysisMapper.class);
            barrier.await(10, TimeUnit.SECONDS);
            try {
                int count = mapper.insert(request(9, "b", false, true));
                other.commit();
                return count;
            } catch (PersistenceException ex) {
                assertEquals(1062, assertInstanceOf(SQLException.class, ex.getCause()).getErrorCode());
                other.rollback();
                return 0;
            }
        }
    }

    /**
     * 上限一致となる予約を競合させる。
     *
     * @param barrier
     *     開始タイミング
     * @param month
     *     利用月
     * @param budget
     *     残り予算
     * @return 予約件数
     * @throws Exception
     *     待機失敗の場合
     */
    private int reserveLast(CyclicBarrier barrier, LocalDate month, BigDecimal budget) throws Exception {
        try (var other = factory.openSession(false)) {
            var mapper = other.getMapper(AiHealthAnalysisMonthMapper.class);
            barrier.await(10, TimeUnit.SECONDS);
            int count = mapper.reserve(month, "v1", budget);
            other.commit();
            return count;
        }
    }

    /**
     * 試行の入力を用意する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param digest
     *     入力の識別値
     * @param scheduled
     *     定期実行の場合はtrue
     * @param stub
     *     スタブの場合はtrue
     * @return 週間の受付条件
     */
    private AiHealthAnalysis request(long seqUserId, String digest, boolean scheduled, boolean stub) {
        return new AiHealthAnalysis(seqUserId, "WEEKLY", scheduled ? "SCHEDULED" : "MANUAL",
                DAY.minusDays(6), DAY, digest.repeat(64 / digest.length()), "model", "route", "v1",
                stub, 1, scheduled ? 2L : null, NOW, NOW.plusMinutes(1));
    }

    /**
     * 本人の利用枠を用意する。
     *
     * @return 試験用の料金
     */
    private AiHealthReservation reservation() {
        return new AiHealthReservation(DAY, "v1", BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE,
                NOW, NOW.plusMinutes(1), null);
    }
}
