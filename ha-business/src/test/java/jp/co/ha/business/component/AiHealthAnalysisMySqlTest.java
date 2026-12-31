package jp.co.ha.business.component;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.mysql.MySQLContainer;

import jp.co.ha.business.aihealth.service.AiHealthAggregationService;
import jp.co.ha.business.aihealth.service.AiHealthAnalysisHistoryService;
import jp.co.ha.business.aihealth.service.AiHealthAnalysisService;
import jp.co.ha.business.aihealth.service.AiHealthConsentService;
import jp.co.ha.business.aihealth.service.AiHealthExecutionService;
import jp.co.ha.business.aihealth.service.AiHealthGenerationService;
import jp.co.ha.business.aihealth.service.AiHealthPromptBuilder;
import jp.co.ha.business.aihealth.service.AiHealthRecoveryService;
import jp.co.ha.business.aihealth.service.AiHealthResponseValidator;
import jp.co.ha.business.aihealth.service.AiHealthRetentionService;
import jp.co.ha.business.aihealth.service.AiHealthUsagePolicy;
import jp.co.ha.business.aihealth.service.AiHealthUsageService.Permission;
import jp.co.ha.business.aihealth.service.AiHealthUsageService;
import jp.co.ha.business.db.crud.HealthInfoWriteService;
import jp.co.ha.business.food.service.NutritionService;
import jp.co.ha.business.user.service.DashboardUserService;
import jp.co.ha.common.aws.BedrockClient;
import jp.co.ha.common.aws.BedrockProperties;
import jp.co.ha.common.aws.BedrockRequest;
import jp.co.ha.common.aws.BedrockResponse;
import jp.co.ha.common.aws.impl.StubBedrockClient;
import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.db.condition.AiHealthAttempt;
import jp.co.ha.db.entity.AiHealthAnalysis;
import jp.co.ha.db.entity.AiHealthAnalysisMonth;
import jp.co.ha.db.entity.DashboardUserInfo;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.mapper.AiHealthAnalysisJobMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisMonthMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisUsageMapper;

/**
 * 専用のMySQL上で分析・照会・中断・退会を確認する。外部には通信しない。
 *
 * @version 1.0.0
 */
@Tag("integration")
public class AiHealthAnalysisMySqlTest {

    /** 週月の両方を実行できる固定日時 */
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 30, 10, 0);
    /** 利用日の基準 */
    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");
    /** 実通信の代わりに使用する料金設定のキー */
    private static final String MODEL = "amazon.nova-lite-v1:0";
    /** 生成回数 */
    private final AtomicInteger calls = new AtomicInteger();
    /** 途中停止を再現する通信先 */
    private final BedrockClient client = mock(BedrockClient.class);

    /** 同じDBの実通信相当とスタブを切り替えて検証する。 */
    @Test
    void controlsExecutionAndRecovery() {
        try (var mysql = new MySQLContainer("mysql:9.7.4.1-work3g.1")) {
            mysql.start();
            var source = new DriverManagerDataSource(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword());
            Flyway.configure().dataSource(source).load().migrate();
            var jdbc = new JdbcTemplate(source);
            for (long id = 7; id <= 12; id++) {
                jdbc.update("""
                        INSERT INTO DASHBOARD_USER_INFO (SEQ_USER_ID, PASSWORD, MAIL_ADDRESS, PASSWORD_EXPIRE,
                            REG_DATE, UPDATE_DATE) VALUES (?, 'fixture', ?, '2099-01-01', NOW(), NOW())
                        """, id, id + "@example.invalid");
                jdbc.update("""
                        INSERT INTO HEALTH_INFO (SEQ_USER_ID, HEIGHT, WEIGHT, BMI, STANDARD_WEIGHT, HEALTH_INFO_REG_DATE,
                            SEQ_BMI_RANGE_MT_ID, REG_DATE, UPDATE_DATE, WAIST_CIRCUMFERENCE)
                        VALUES (?, 170, 62, 21, 64, ?, 1, NOW(), NOW(), 75)
                        """, id, NOW.minusHours(1));
            }
            var runner = runner(mysql, NOW, false);
            runner.run(first -> runner(mysql, NOW.plusDays(1), false).run(second -> {
                verifyExecution(first, second, jdbc);
                runner(mysql, NOW, false).withPropertyValues("aws.bedrock.enabled=false")
                        .run(stopped -> verifyStopped(stopped, jdbc));
                runner(mysql, NOW, true).run(stub -> verifyStub(stub, jdbc));
                verifyInterruption(first, second);
                verifyRecovery(first, jdbc);
            }));
            runner(mysql, NOW.plusMonths(5), false).run(context -> {
                context.getBean(AiHealthRetentionService.class).purge();
                assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM AI_HEALTH_ANALYSIS", Integer.class));
                assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM AI_HEALTH_ANALYSIS_USAGE", Integer.class));
                assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM AI_HEALTH_ANALYSIS_MONTH", Integer.class));
            });
        }
    }

    /**
     * 世代の異なる実行元を同じ料金・同意設定で起動する。
     *
     * @param mysql
     *     試験専用のインスタンス
     * @param now
     *     アプリケーションの現在時刻
     * @param stub
     *     スタブ設定か
     * @return アプリケーションの構成
     */
    private ApplicationContextRunner runner(MySQLContainer mysql, LocalDateTime now, boolean stub) {
        var runner = DashboardUserTransactionTest.userTransactionRunner(Clock.fixed(now.atZone(TOKYO).toInstant(), TOKYO))
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withPropertyValues("spring.config.location=classpath:/common.yml", "aws.bedrock.enabled=true",
                        "aws.bedrock.stubflag=" + stub, "aws.bedrock.model-id=" + MODEL,
                        "ai-health.input-bound.model-id=" + MODEL, "ai-health.input-bound.prompt-version=advice-v1",
                        "ai-health.input-bound.overhead-tokens=64", "ai-health.usage.max-input-tokens=10000",
                        "spring.datasource.url=" + mysql.getJdbcUrl(), "spring.datasource.username=" + mysql.getUsername(),
                        "spring.datasource.password=" + mysql.getPassword())
                .withBean(BedrockClient.class, () -> stub ? new StubBedrockClient() : client)
                .withBean(AiHealthPromptBuilder.class).withBean(AiHealthResponseValidator.class)
                .withBean(AiHealthGenerationService.class).withBean(AiHealthUsagePolicy.class)
                .withBean(AiHealthConsentService.class).withBean(AiHealthUsageService.class)
                .withBean(NutritionService.class).withBean(AiHealthAggregationService.class)
                .withBean(AiHealthAnalysisHistoryService.class).withBean(AiHealthExecutionService.class)
                .withBean(AiHealthAnalysisService.class).withBean(HealthInfoWriteService.class);
        return stub ? runner : runner.withBean(BedrockProperties.class,
                () -> new BedrockProperties(3000, 25000, 30000, 35000, 1, 1000, MODEL, null));
    }

    /**
     * 生成中の別タスク、手動と翌日定期の再利用、所有者と同意の境界を検証する。
     *
     * @param context
     *     専用DBに接続するアプリケーション
     * @param jdbc
     *     別接続での確認
     * @param second
     *     定期実行用タスク
     * @throws Exception
     *     並列試験に失敗した場合
     */
    private void verifyExecution(AssertableApplicationContext context, AssertableApplicationContext second,
            JdbcTemplate jdbc) throws Exception {
        var service = context.getBean(AiHealthAnalysisService.class);
        var history = context.getBean(AiHealthAnalysisHistoryService.class);
        var consent = context.getBean(AiHealthConsentService.class);
        var jobs = second.getBean(AiHealthAnalysisJobMapper.class);
        var base = NOW.plusDays(1).toLocalDate();
        jobs.insert("WEEKLY", base, "fixture", NOW.plusDays(2));
        var job = jobs.lock("WEEKLY", base);
        for (long id = 7; id <= 12; id++) {
            consent.agree(id, "v1", 0);
        }
        consent.changeSchedule(7, 1, 1, true);
        var scheduled = second.getBean(AiHealthAnalysisService.class);
        var tx = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
        assertThrows(IllegalTransactionStateException.class,
                () -> tx.executeWithoutResult(_ -> service.manual(7, 7)));
        assertEquals("RESERVATION_REJECTED", service.manual(7, 7).errorCode());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM AI_HEALTH_ANALYSIS", Integer.class));
        context.getBean(AiHealthAnalysisMonthMapper.class).insert(new AiHealthAnalysisMonth(
                NOW.toLocalDate().withDayOfMonth(1), BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ZERO,
                "tokyo-20261229", true));
        doAnswer(call -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            assertTrue(TransactionSynchronizationManager.getResourceMap().isEmpty());
            calls.incrementAndGet();
            try (var pool = Executors.newSingleThreadExecutor()) {
                var concurrent = pool.submit(() -> scheduled.scheduled(7, job));
                assertEquals("PROCESSING", concurrent.get(8, TimeUnit.SECONDS).status());
            }
            return response(call.getArgument(0));
        }).when(client).converse(any());
        var result = service.manual(7, 7);
        assertEquals("SUCCESS", result.status(), result.errorCode());
        long id = result.analysisId();
        assertEquals(120, result.result().outputTokens());
        assertTrue(result.result().settledUsd().signum() > 0);
        assertTrue(scheduled.scheduled(7, job).reused());
        assertTrue(service.manual(7, 7).reused());
        assertEquals(result.result(), history.latest(7).orElseThrow());
        assertEquals(result.result(), history.latest(7, "WEEKLY").orElseThrow());
        assertTrue(history.latest(7, "MONTHLY").isEmpty());
        assertEquals("SUCCESS", history.state(7, id).orElseThrow().status());
        assertTrue(history.detail(8, id).isEmpty());
        assertTrue(history.state(8, id).isEmpty());
        assertEquals(0, history.history(8, null, null, null, 0).total());
        assertEquals(1, history.history(7, "WEEKLY", base.minusDays(1), base.minusDays(1), 0).items().size());
        assertTrue(history.history(7, null, null, null, 1).items().isEmpty());
        consent.stop(7, 1);
        assertTrue(history.latest(7).isEmpty());
        assertEquals(result.result(), history.detail(7, id).orElseThrow());
        assertEquals(1, calls.get());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM AI_HEALTH_ANALYSIS_USAGE", Integer.class));
        consent.agree(7, "v1", 2);
    }

    /**
     * 同意を維持したまま生成停止で起動し、保存済み結果だけを本人が参照できることを確かめる。
     *
     * @param context
     *     新規生成を停止したアプリケーション
     * @param jdbc
     *     別接続からの予約と実行件数の確認
     */
    private void verifyStopped(AssertableApplicationContext context, JdbcTemplate jdbc) {
        var service = context.getBean(AiHealthAnalysisService.class);
        var history = context.getBean(AiHealthAnalysisHistoryService.class);
        assertTrue(context.getBean(AiHealthConsentService.class).find(7).active());
        assertEquals("DISABLED", service.manual(7, 30).errorCode());
        var page = history.history(7, null, null, null, 0);
        assertEquals(1, page.items().size());
        long id = page.items().getFirst().analysisId();
        assertEquals(id, history.report(7, id).orElseThrow().item().analysisId());
        assertTrue(history.report(8, id).isEmpty());
        assertEquals(1, calls.get());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM AI_HEALTH_ANALYSIS", Integer.class));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM AI_HEALTH_ANALYSIS_USAGE", Integer.class));
    }

    /**
     * スタブで実使用分を参照せず、元記録の編集・論理削除と本文消去を一括で行う。
     *
     * @param context
     *     専用DBに接続するアプリケーション
     * @param jdbc
     *     別接続での確認
     */
    private void verifyStub(AssertableApplicationContext context, JdbcTemplate jdbc) {
        var history = context.getBean(AiHealthAnalysisHistoryService.class);
        var service = context.getBean(AiHealthAnalysisService.class);
        assertTrue(history.latest(7).isEmpty());
        var weekly = service.manual(7, 7);
        assertEquals("SUCCESS", weekly.status(), weekly.errorCode());
        assertTrue(weekly.result().stub());
        assertEquals("SUCCESS", service.manual(7, 30).status());
        assertEquals(2, history.history(7, null, null, null, 0).total());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM AI_HEALTH_ANALYSIS_USAGE", Integer.class));
        var row = new HealthInfo();
        row.setSeqHealthInfoId(jdbc.queryForObject("SELECT SEQ_HEALTH_INFO_ID FROM HEALTH_INFO WHERE SEQ_USER_ID=7", Long.class));
        row.setSeqUserId(7L);
        row.setWeight(BigDecimal.valueOf(65));
        var writes = context.getBean(HealthInfoWriteService.class);
        writes.update(row);
        assertTrue(history.detail(7, weekly.analysisId()).isEmpty());
        var edited = service.manual(7, 7);
        assertFalse(edited.reused());
        var moved = new HealthInfo();
        moved.setSeqHealthInfoId(row.getSeqHealthInfoId());
        moved.setHealthInfoRegDate(NOW.minusDays(1));
        writes.update(moved);
        assertTrue(history.detail(7, edited.analysisId()).isEmpty());
        assertEquals("SUCCESS", service.manual(7, 7).status());
        row.setDeleteFlag(true);
        writes.update(row);
        assertTrue(history.latest(7).isEmpty());
        assertEquals("INSUFFICIENT_DATA", service.manual(7, 7).errorCode());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM AI_HEALTH_ANALYSIS WHERE RESULT_JSON IS NOT NULL",
                Integer.class));
    }

    /**
     * 予約直後と送信許可直後で呼出元を止め、翌日の別プロセス相当の接続から期限切れを復旧する。
     *
     * @param first
     *     実行を受け付けたアプリケーション
     * @param second
     *     復旧するアプリケーション
     */
    private void verifyInterruption(AssertableApplicationContext first, AssertableApplicationContext second) {
        var tx = new TransactionTemplate(first.getBean(PlatformTransactionManager.class));
        var analyses = first.getBean(AiHealthAnalysisMapper.class);
        var usage = first.getBean(AiHealthUsageService.class);
        var ledger = second.getBean(AiHealthAnalysisUsageMapper.class);
        var recovery = second.getBean(AiHealthRecoveryService.class);
        var date = NOW.toLocalDate();
        for (boolean sent : List.of(false, true)) {
            var row = new AiHealthAnalysis(12, "WEEKLY", "MANUAL", date.minusDays(6), date,
                    (sent ? "a" : "b").repeat(64), MODEL, "ap-northeast-1", "advice-v1", false,
                    1, null, NOW, NOW.plusMinutes(2));
            long generation = tx.execute(_ -> {
                assertEquals(1, analyses.insert(row));
                return usage.reserve(new AiHealthAttempt(12, row.getAnalysisId(), 1), 3000, 1000, null);
            });
            var attempt = new AiHealthAttempt(12, row.getAnalysisId(), 1);
            if (sent) {
                assertEquals(Permission.SEND, usage.authorize(attempt, generation));
            }
            assertEquals(1, recovery.recoverExpired());
            assertEquals(0, recovery.recoverExpired());
            assertEquals(sent ? "UNKNOWN" : "RELEASED", ledger.find(attempt).usageStatus());
            assertThrows(IllegalStateException.class, () -> usage.authorize(attempt, generation));
            if (sent) {
                recovery.reconcile(attempt, true);
                assertEquals("UNBILLED", ledger.find(attempt).outcome());
            }
        }
        assertEquals(1, calls.get());
    }

    /**
     * 使用量不明、撤回、不正回答、料金確定後のDB異常、退会を別の利用者で検証する。
     *
     * @param context
     *     専用DBに接続するアプリケーション
     * @param jdbc
     *     別接続での確認
     * @throws Exception
     *     通信モックを設定できない場合
     */
    private void verifyRecovery(AssertableApplicationContext context, JdbcTemplate jdbc) throws Exception {
        var service = context.getBean(AiHealthAnalysisService.class);
        var usage = context.getBean(AiHealthAnalysisUsageMapper.class);
        var recovery = context.getBean(AiHealthRecoveryService.class);
        var consent = context.getBean(AiHealthConsentService.class);
        doThrow(new SystemException(CommonErrorCode.AWS_BEDROCK_RESULT_UNKNOWN, "fixture")).when(client).converse(any());
        var timeout = service.manual(8, 7);
        assertEquals("UNKNOWN", timeout.status());
        assertEquals(timeout, service.manual(8, 7));
        var attempt = new AiHealthAttempt(8, timeout.analysisId(), 1);
        assertEquals("UNKNOWN", usage.find(attempt).usageStatus());
        recovery.reconcile(attempt, false);
        assertEquals("MAXIMUM", usage.find(attempt).outcome());
        assertThrows(IllegalStateException.class, () -> recovery.reconcile(attempt, false));
        doAnswer(call -> {
            consent.stop(9, 1);
            return response(call.getArgument(0));
        }).when(client).converse(any());
        var stopped = service.manual(9, 7);
        assertEquals("SKIPPED", stopped.status());
        assertEquals("DISCARDED", usage.find(new AiHealthAttempt(9, stopped.analysisId(), 1)).outcome());
        doReturn(new BedrockResponse(List.of(new BedrockResponse.Block("TEXT", "invalid-marker")),
                "end_turn", 4, 3, 7, "invalid", false)).when(client).converse(any());
        var invalid = service.manual(10, 7);
        assertEquals("FAILED", invalid.status());
        assertEquals("SETTLED", usage.find(new AiHealthAttempt(10, invalid.analysisId(), 1)).usageStatus());
        doAnswer(call -> response(call.getArgument(0))).when(client).converse(any());
        jdbc.execute("""
                ALTER TABLE AI_HEALTH_ANALYSIS ADD CONSTRAINT TEST_RESULT_FAILURE
                    CHECK (SEQ_USER_ID <> 11 OR STATUS <> 'SUCCESS')
                """);
        assertThrows(DataAccessException.class, () -> service.manual(11, 7));
        var held = service.manual(11, 7);
        assertEquals("UNKNOWN", held.status());
        assertEquals("UNKNOWN", usage.find(new AiHealthAttempt(11, held.analysisId(), 1)).usageStatus());
        var user = new DashboardUserInfo();
        user.setSeqUserId(11L);
        user.setDeleteFlag(true);
        context.getBean(DashboardUserService.class).updateSelectiveById(user);
        assertNull(usage.find(new AiHealthAttempt(11, held.analysisId(), 1)));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM AI_HEALTH_ANALYSIS WHERE SEQ_USER_ID=11", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT RESERVED_COUNT FROM AI_HEALTH_ANALYSIS_DAY", Integer.class));
        verify(client, times(5)).converse(any());
    }

    /**
     * スタブの有効な回答に架空の使用量だけを加える。
     *
     * @param request
     *     許可済み要求
     * @return 実通信形式のテスト応答
     */
    private BedrockResponse response(BedrockRequest request) {
        return new BedrockResponse(new StubBedrockClient().converse(request).blocks(),
                "end_turn", 700, 120, 820, "fixture", false);
    }
}
