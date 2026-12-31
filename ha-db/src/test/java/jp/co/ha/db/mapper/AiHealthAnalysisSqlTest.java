package jp.co.ha.db.mapper;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.apache.ibatis.reflection.SystemMetaObject;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import jp.co.ha.db.condition.AiHealthAttempt;
import jp.co.ha.db.condition.AiHealthHistoryCondition;
import jp.co.ha.db.condition.AiHealthReservation;
import jp.co.ha.db.condition.AiHealthSettlement;
import jp.co.ha.db.dto.AiHealthHistoryItem;
import jp.co.ha.db.dto.AiHealthHistoryRow;
import jp.co.ha.db.dto.AiHealthMeasurement;
import jp.co.ha.db.dto.AnalysisMeal;
import jp.co.ha.db.dto.WorkoutLine;
import jp.co.ha.db.entity.AiHealthAnalysis;
import jp.co.ha.db.entity.AiHealthAnalysisJob;

/**
 * 分析用Mapperの実際のXMLからバインド値、検索条件、ロックと結果の対応を検証する。
 *
 * @version 1.0.0
 */
public class AiHealthAnalysisSqlTest {

    /** 判定日時 */
    private static final LocalDateTime NOW = LocalDateTime.of(2024, 2, 29, 12, 0);
    /** 受付日 */
    private static final LocalDate DAY = NOW.toLocalDate();
    /** 検査するMapper */
    private static final List<Class<?>> MAPPERS = List.of(AiHealthAnalysisMapper.class,
            AiHealthAnalysisConsentMapper.class, AiHealthAnalysisUsageMapper.class, AiHealthAnalysisSlotMapper.class,
            AiHealthAnalysisDayMapper.class, AiHealthAnalysisUserDayMapper.class, AiHealthAnalysisMonthMapper.class,
            AiHealthAnalysisJobMapper.class);
    /** 読み込んだMapper XML */
    private final Configuration config = new Configuration();

    /** 本番XMLをテストごとに読み込む。 */
    public AiHealthAnalysisSqlTest() {
        MAPPERS.forEach(config::addMapper);
    }

    /** 未完了の試行の再読取、本人照会と削除の絞り込みを確認する。 */
    @Test
    void guardsRecoveryAndVisibility() {
        var mapper = AiHealthAnalysisMapper.class;
        var attempt = new AiHealthAttempt(5L, 17L, 2);
        assertTrue(bindings(mapper, "lockState", attempt, 5L, 17L, 2).endsWith("FOR UPDATE"));
        assertTrue(bindings(mapper, "findProcessing", Map.of("seqUserId", 5L), 5L)
                .contains("STATUS = 'PROCESSING'"));
        assertTrue(bindings(mapper, "findVisibleState", Map.of("seqUserId", 5L, "analysisId", 17L,
                "stub", true, "now", NOW), 5L, 17L, true, NOW).contains("U.DELETE_FLAG = FALSE"));
        assertTrue(bindings(mapper, "invalidateGoals", Map.of("seqUserId", 5L, "now", NOW, "from", DAY),
                NOW, 5L, DAY).contains("END_DATE >= ?"));
        assertTrue(bindings(mapper, "findUnfinished", Map.of("seqUserId", 5L), 5L)
                .contains("STATUS IN ('PROCESSING', 'UNKNOWN')"));
        assertTrue(bindings(mapper, "matchesInput", Map.of("seqUserId", 5L, "analysisId", 17L, "digest", "d"),
                5L, 17L, "d").contains("INVALIDATED_AT IS NULL"));
        assertTrue(bindings(mapper, "findPurgeOwners",
                Map.of("after", 1L, "limit", 25, "threshold", DAY, "now", NOW), NOW, DAY, DAY, 1L, 25)
                .endsWith("ORDER BY SEQ_USER_ID ASC LIMIT ?"));
    }

    /** 退会・元データ変更時に本人と対象行をロックし、通信枠の回収を未確定の期限切れに限定する。 */
    @Test
    void locksSourcesAndReleasesExpiredSlot() {
        config.addMapper(DashboardUserInfoMapper.class);
        config.addMapper(HealthInfoMapper.class);
        config.addMapper(WorkoutMapper.class);
        assertTrue(bindings(DashboardUserInfoMapper.class, "lockDeleteFlag", Map.of("seqUserId", 5L), 5L)
                .endsWith("FOR UPDATE"));
        assertTrue(bindings(HealthInfoMapper.class, "lockMeasurement",
                Map.of("seqHealthInfoId", 17L, "seqUserId", 5L), 17L, 5L).endsWith("FOR UPDATE"));
        assertTrue(bindings(WorkoutMapper.class, "lockDate", Map.of("seqUserId", 5L, "id", 8L), 5L, 8L)
                .endsWith("FOR UPDATE"));
        var sql = bindings(AiHealthAnalysisSlotMapper.class, "releaseExpired", Map.of("now", NOW), NOW);
        assertTrue(sql.contains("S.LEASE_UNTIL <= ?"));
        assertTrue(sql.contains("B.USAGE_STATUS = 'UNKNOWN'"));
    }

    /** デバッグ時にも分析用SQLの引数と結果行を記録しない共通設定を確認する。 */
    @Test
    void suppressesMapperLogs() {
        new ApplicationContextRunner().withInitializer(new ConfigDataApplicationContextInitializer())
                .withPropertyValues("spring.config.location=classpath:/common.yml", "logging.level.root=DEBUG")
                .run(context -> {
                    var environment = context.getEnvironment();
                    for (var mapper : MAPPERS) {
                        assertEquals("OFF", environment.getProperty("logging.level." + mapper.getName()));
                    }
                    for (var statement : List.of("HealthInfoMapper.findAnalysisMeasurements",
                            "HealthInfoMapper.lockMeasurement", "WorkoutMapper.lockDate", "DashboardUserInfoMapper.lockDeleteFlag",
                            "DashboardUserInfoMapper.findCurrentVersion", "DashboardUserInfoMapper.lockActiveSeqUserId",
                            "UserHealthGoalMapper.findActiveBySeqUserId",
                            "WorkoutMapper.findLines", "MealMapper.findAnalysisMeals", "MealDetailMapper.countByDate",
                            "MealNutritionMapper.sumByDateAndStatus", "NutritionGoalMapper.findEffective")) {
                        assertEquals("OFF", environment.getProperty("logging.level.jp.co.ha.db.mapper." + statement));
                    }
                });
    }

    /** 本人と実行世代をロックし、定期の取得世代・期限・上限を一つの更新で照合する。 */
    @Test
    void locksOnlyCurrentOwnerAndAttempt() {
        config.addMapper(DashboardUserInfoMapper.class);
        String owner = bindings(DashboardUserInfoMapper.class, "lockActiveSeqUserId", Map.of("seqUserId", 7L), 7L);
        assertEquals("SELECT SEQ_USER_ID FROM DASHBOARD_USER_INFO WHERE SEQ_USER_ID = ? AND DELETE_FLAG = FALSE "
                + "FOR UPDATE", owner);
        String query = bindings(AiHealthAnalysisMapper.class, "lockAttempt", new AiHealthAttempt(7, 81, 3),
                7L, 81L, 3);
        assertTrue(query.endsWith("SEQ_USER_ID = ? AND ANALYSIS_ID = ? AND ATTEMPT_NO = ? "
                + "AND STATUS = 'PROCESSING' AND INVALIDATED_AT IS NULL FOR UPDATE"));
        var statement = config.getMappedStatement(AiHealthAnalysisMapper.class.getName() + ".lockAttempt");
        assertTrue(statement.isFlushCacheRequired());
        assertFalse(statement.isUseCache());
        assertEquals(List.of("PERIOD_TYPE", "END_DATE", "CONSENT_GENERATION", "SCHEDULE_GENERATION",
                "MODEL_ID", "ROUTE_ID", "STUB", "EXPIRES_AT"), statement.getResultMaps().getFirst()
                        .getConstructorResultMappings().stream().map(arg -> arg.getColumn()).toList());
        var job = new AiHealthAnalysisJob("WEEKLY", DAY, "run", 3, NOW.plusHours(1), 0, "RUNNING");
        String claim = bindings(AiHealthAnalysisJobMapper.class, "claim",
                Map.of("job", job, "now", NOW, "limit", 100), "WEEKLY", DAY, "run", 3L, NOW, 100);
        assertTrue(claim.contains("PROCESSED_COUNT = PROCESSED_COUNT + 1"));
        assertTrue(claim.endsWith("RUN_ID = ? AND GENERATION = ? AND STATUS = 'RUNNING' "
                + "AND LEASE_UNTIL > ? AND PROCESSED_COUNT < ?"));
        var release = bindings(AiHealthAnalysisJobMapper.class, "releaseClaim", Map.of("job", job, "now", NOW),
                "WEEKLY", DAY, "run", 3L, NOW);
        assertTrue(release.contains("PROCESSED_COUNT = PROCESSED_COUNT - 1"));
        assertTrue(release.endsWith("RUN_ID = ? AND GENERATION = ? AND STATUS = 'RUNNING' "
                + "AND LEASE_UNTIL > ? AND PROCESSED_COUNT > 0"));
        assertTrue(bindings(AiHealthAnalysisMonthMapper.class, "settle",
                Map.of("usageMonth", DAY, "maxUsd", BigDecimal.ONE, "amount", BigDecimal.TEN),
                BigDecimal.ONE, BigDecimal.TEN, BigDecimal.TEN, BigDecimal.ONE, DAY,
                BigDecimal.ONE, BigDecimal.ONE, BigDecimal.TEN).contains("RECONCILED = IF(? > ?, FALSE, RECONCILED)"));
    }

    /** 本人の連続した2期間で同じ行から腹囲を取得し、翌日0時を含めない。 */
    @Test
    void selectsOnlyLastMeasurementPerDay() {
        config.addMapper(HealthInfoMapper.class);
        var params = Map.of("seqUserId", 7L, "from", DAY.minusDays(13), "until", DAY.plusDays(1));
        String query = bindings(HealthInfoMapper.class, "findAnalysisMeasurements", params,
                7L, DAY.minusDays(13), DAY.plusDays(1));
        assertTrue(query.contains("SEQ_USER_ID = ? AND DELETE_FLAG = FALSE"));
        assertTrue(query.contains("HEALTH_INFO_REG_DATE >= ? AND HEALTH_INFO_REG_DATE < ?"));
        assertTrue(query.contains("PARTITION BY DATE(HEALTH_INFO_REG_DATE) ORDER BY HEALTH_INFO_REG_DATE DESC, "
                + "SEQ_HEALTH_INFO_ID DESC"));
        assertTrue(query.contains("WHERE DAILY_RANK = 1 ORDER BY HEALTH_INFO_REG_DATE"));
        var result = config.getMappedStatement(HealthInfoMapper.class.getName() + ".findAnalysisMeasurements")
                .getResultMaps().getFirst();
        assertEquals(AiHealthMeasurement.class, result.getType());
        assertEquals(List.of("SEQ_HEALTH_INFO_ID", "HEALTH_INFO_REG_DATE", "UPDATE_DATE", "WEIGHT", "BMI",
                "BODY_FAT_PERCENTAGE", "MUSCLE_MASS", "WAIST_CIRCUMFERENCE"),
                result.getConstructorResultMappings().stream().map(arg -> arg.getColumn()).toList());
    }

    /** 結果行を文字列に変換しても測定値、内部ID、運動種目名やメモが残らない。 */
    @Test
    void redactsAggregationRows() {
        var measurement = new AiHealthMeasurement(77, NOW, NOW, BigDecimal.TEN, BigDecimal.ONE,
                null, null, new BigDecimal("70.125"));
        var meal = new AnalysisMeal(78, DAY, 2);
        var workout = new WorkoutLine(79L, DAY, "試験用メモ", 1, 1L, "試験用種目", "脚", "WEIGHTED",
                10, null, null, null, null, 1, BigDecimal.TEN, 10, null, NOW);
        assertEquals("AiHealthMeasurement", measurement.toString());
        assertEquals("AnalysisMeal", meal.toString());
        assertEquals("WorkoutLine", workout.toString());
    }

    /** 明細のないスタブでも履歴全件を外部結合しないよう、同意中の本人の最新一件を先に絞る。 */
    @Test
    void limitsLatestBeforeJoiningUsage() {
        String sql = bindings(AiHealthAnalysisMapper.class, "findLatest",
                Map.of("seqUserId", 7L, "stub", true, "consentVersion", "v1", "now", NOW),
                "v1", 7L, true, NOW);
        assertTrue(sql.contains("U.DELETE_FLAG = FALSE"));
        assertTrue(sql.contains("C.CONSENTED = TRUE AND C.CONSENT_VERSION = ?"));
        assertTrue(sql.contains("H.SEQ_USER_ID = ? AND H.STUB = ? AND H.STATUS = 'SUCCESS' "
                + "AND H.INVALIDATED_AT IS NULL AND H.EXPIRES_AT > ? "
                + "ORDER BY H.COMPLETED_AT DESC, H.ANALYSIS_ID DESC LIMIT 1 )"));
        assertTrue(sql.indexOf("LIMIT 1") < sql.indexOf("LEFT OUTER JOIN AI_HEALTH_ANALYSIS_USAGE"));
        assertTrue(sql.contains("B.ANALYSIS_ID = A.ANALYSIS_ID AND B.ATTEMPT_NO = A.ATTEMPT_NO"));
    }

    /** 起動元を除く重複判定のキー、スタブの分離、定期世代のNULLを照合する。 */
    @Test
    void bindsNaturalKeyAndGeneratedId() {
        String digest = "a".repeat(64);
        var row = new AiHealthAnalysis(7, "WEEKLY", "MANUAL", DAY.minusDays(6), DAY,
                digest, "model", "route", "v1", true, 2, null, NOW, NOW.plusMinutes(1));
        assertNull(row.getAnalysisId());
        String sql = bindings(AiHealthAnalysisMapper.class, "insert", row, 7L, "WEEKLY", "MANUAL",
                DAY.minusDays(6), DAY, digest, "model", "route", "v1", true, 2L, null, NOW, NOW.plusMinutes(1),
                7L, 2L, "MANUAL", null);
        assertTrue(sql.contains("C.CONSENTED = TRUE"));
        assertFalse(sql.contains("RESULT_JSON"));
        row.setAnalysisId(81L);
        assertEquals(81L, row.getAnalysisId());
        assertEquals(7, row.getSeqUserId());
        assertEquals("WEEKLY", row.getPeriodType());
        assertEquals("MANUAL", row.getExecutionType());
        assertEquals(DAY.minusDays(6), row.getStartDate());
        assertEquals(DAY, row.getEndDate());
        assertEquals(digest, row.getInputDigest());
        assertEquals("model", row.getModelId());
        assertEquals("route", row.getRouteId());
        assertEquals("v1", row.getPromptVersion());
        assertTrue(row.isStub());
        assertEquals(2, row.getConsentGeneration());
        assertNull(row.getScheduleGeneration());
        assertEquals(NOW, row.getStartedAt());
        assertEquals(NOW.plusMinutes(1), row.getExpiresAt());
        String lock = bindings(AiHealthAnalysisMapper.class, "lockDuplicate", row,
                7L, "WEEKLY", DAY.minusDays(6), DAY, digest, "model", "route", "v1", true);
        assertTrue(lock.endsWith("AND STUB = ? FOR UPDATE"));
        assertFalse(lock.contains("EXECUTION_TYPE"));
        assertFalse(row.toString().contains(digest));
    }

    /** 表示用には照合値を渡さず、どちらの文字列表現にも総評や照合値を含めない。 */
    @Test
    void separatesHistoryFieldsForDisplayAndLogging() {
        var row = new AiHealthHistoryRow(81, "WEEKLY", "MANUAL", DAY.minusDays(6), DAY, NOW, true,
                "概要", "a".repeat(64));
        var item = row.item();
        assertEquals(new AiHealthHistoryItem(81, "WEEKLY", "MANUAL", DAY.minusDays(6), DAY, NOW, true, "概要"), item);
        assertEquals("AiHealthHistoryRow", row.toString());
        assertEquals("AiHealthHistoryItem", item.toString());
    }

    /** 条件を省略しても本人・未削除・モード・失効の条件を外さず、一覧と件数を揃える。 */
    @Test
    void keepsOwnerAndMatchingPageConditions() {
        var all = new AiHealthHistoryCondition(7, false, NOW, null, null, null, 20, 20);
        String count = bindings(AiHealthAnalysisMapper.class, "countHistory", all, 7L, false, NOW);
        assertTrue(count.contains("U.DELETE_FLAG = FALSE"));
        assertTrue(count.endsWith("A.SEQ_USER_ID = ? AND A.STUB = ? AND A.STATUS = 'SUCCESS' "
                + "AND A.INVALIDATED_AT IS NULL AND A.EXPIRES_AT > ?"));
        var period = new AiHealthHistoryCondition(7, true, NOW, "MONTHLY", DAY, DAY.plusDays(1), 40, 20);
        String page = bindings(AiHealthAnalysisMapper.class, "findHistory", period,
                7L, true, NOW, "MONTHLY", DAY, DAY.plusDays(1), 20, 40L);
        assertTrue(page.contains("A.INPUT_DIGEST,"));
        var result = config.getMappedStatement(AiHealthAnalysisMapper.class.getName() + ".findHistory")
                .getResultMaps().getFirst();
        assertEquals(AiHealthHistoryRow.class, result.getType());
        var args = result.getConstructorResultMappings();
        assertEquals("ANALYSIS_ID", args.getFirst().getColumn());
        assertEquals("INPUT_DIGEST", args.getLast().getColumn());
        String filtered = bindings(AiHealthAnalysisMapper.class, "countHistory", period,
                7L, true, NOW, "MONTHLY", DAY, DAY.plusDays(1));
        assertEquals(filtered.substring(filtered.indexOf("FROM ")), page.substring(page.indexOf("FROM "),
                page.indexOf(" ORDER BY")));
        assertTrue(page.endsWith("ORDER BY A.COMPLETED_AT DESC, A.ANALYSIS_ID DESC LIMIT ? OFFSET ?"));
        String detail = bindings(AiHealthAnalysisMapper.class, "findDetail",
                Map.of("seqUserId", 7L, "analysisId", 81L, "stub", false, "now", NOW), 7L, false, NOW, 81L);
        assertTrue(detail.contains("B.ATTEMPT_NO = A.ATTEMPT_NO"));
        assertTrue(detail.endsWith("AND A.ANALYSIS_ID = ?"));
    }

    /** 予約の料金版、所有者と試行番号、精算のNULL値と状態条件を照合する。 */
    @Test
    void bindsUsageAndConditionalUpdates() {
        var attempt = new AiHealthAttempt(7, 81, 3);
        var reserve = new AiHealthReservation(DAY, "v1", BigDecimal.ONE, BigDecimal.TEN,
                new BigDecimal("0.000000000001"), NOW, NOW.plusMinutes(2), null);
        String sql = bindings(AiHealthAnalysisUsageMapper.class, "reserve",
                Map.of("attempt", attempt, "reservation", reserve),
                DAY, null, "v1", BigDecimal.ONE, BigDecimal.TEN, reserve.maxUsd(), NOW, reserve.reservedUntil(),
                7L, 81L, 3, NOW, DAY, NOW, null);
        assertTrue(sql.contains("A.STUB = FALSE AND A.STATUS = 'PROCESSING'"));
        var settlement = new AiHealthSettlement(BigDecimal.ZERO, null, 0, null, "REJECTED", null);
        String settle = bindings(AiHealthAnalysisUsageMapper.class, "settle",
                Map.of("attempt", attempt, "settlement", settlement),
                BigDecimal.ZERO, null, 0, null, "REJECTED", null, 7L, 81L, 3);
        assertTrue(settle.endsWith("AND B.USAGE_STATUS IN ('SENT', 'UNKNOWN')"));
        String release = bindings(AiHealthAnalysisUsageMapper.class, "release",
                Map.of("attempt", attempt, "outcome", "CANCEL"), "CANCEL", 7L, 81L, 3);
        assertTrue(release.endsWith("AND B.USAGE_STATUS = 'RESERVED'"));
        String stop = bindings(AiHealthAnalysisConsentMapper.class, "stop",
                Map.of("seqUserId", 7L, "consentGeneration", 4L, "now", NOW), NOW, 7L, 4L);
        assertTrue(stop.contains("SCHEDULED = FALSE"));
        assertFalse(attempt.toString().contains("81"));
        assertFalse(reserve.toString().contains("v1"));
        assertFalse(settlement.toString().contains("REJECTED"));
    }

    /** 期間内の未削除記録がある本人に限り、上限適用前の母数と安定順の候補を一度に取得する。 */
    @Test
    void boundsScheduledCandidates() {
        var until = NOW.plusDays(7);
        var sql = bindings(AiHealthAnalysisConsentMapper.class, "findScheduled",
                Map.of("consentVersion", "v1", "from", NOW, "until", until, "periodType", "WEEKLY", "limit", 2),
                "v1", NOW, until, "WEEKLY", until, "WEEKLY", 2);
        assertTrue(sql.contains("COUNT(*) OVER () AS TOTAL_COUNT"));
        assertTrue(sql.contains("U.DELETE_FLAG = FALSE"));
        assertTrue(sql.contains("C.CONSENTED = TRUE AND C.CONSENT_VERSION = ? AND C.SCHEDULED = TRUE"));
        assertTrue(sql.contains("H.DELETE_FLAG = FALSE AND H.HEALTH_INFO_REG_DATE >= ? AND H.HEALTH_INFO_REG_DATE < ?"));
        assertTrue(sql.endsWith("ASC, C.SEQ_USER_ID ASC LIMIT ?"));
    }

    /** 全取得型を実際の引数順・型で生成し、結果列と文字列化での情報保護を確認する。 */
    @Test
    void mapsRecordColumnsAndRedactsValues() {
        for (var mapper : MAPPERS) {
            for (var method : mapper.getDeclaredMethods()) {
                var statement = config.getMappedStatement(mapper.getName() + "." + method.getName());
                if (method.getName().startsWith("lock")) {
                    assertTrue(statement.isFlushCacheRequired());
                    assertFalse(statement.isUseCache());
                }
                for (var map : statement.getResultMaps()) {
                    if (!map.getType().isRecord()) {
                        continue;
                    }
                    var fields = map.getType().getRecordComponents();
                    var args = map.getConstructorResultMappings();
                    assertEquals(fields.length, args.size());
                    for (int i = 0; i < fields.length; i++) {
                        assertEquals(fields[i].getType(), args.get(i).getJavaType());
                        assertEquals(fields[i].getName().replaceAll("([A-Z])", "_$1").toUpperCase(Locale.ROOT),
                                args.get(i).getColumn());
                    }
                    var types = args.stream().<Class<?>>map(arg -> arg.getJavaType()).toList();
                    var values = types.stream().map(type -> sample(type)).toList();
                    var result = config.getObjectFactory().create(map.getType(), types, values);
                    assertEquals(map.getType().getSimpleName(), result.toString());
                }
            }
        }
    }

    /**
     * 結果型の動作検査用に架空の値を作る。
     *
     * @param type
     *     結果列の型
     * @return 対応する値
     */
    private Object sample(Class<?> type) {
        return Map.of(String.class, "fixture", long.class, 7L, int.class, 3, boolean.class, true,
                Long.class, 8L, Integer.class, 5, LocalDate.class, DAY, LocalDateTime.class, NOW,
                BigDecimal.class, BigDecimal.TEN).get(type);
    }

    /**
     * XMLから組み立てたSQLにバインドされる値を順序とともに照合する。
     *
     * @param mapper
     *     対象Mapper
     * @param method
     *     SQL ID
     * @param input
     *     入力
     * @param expected
     *     期待するバインド値
     * @return 空白を正規化したSQL
     */
    private String bindings(Class<?> mapper, String method, Object input, Object... expected) {
        var bound = config.getMappedStatement(mapper.getName() + "." + method).getBoundSql(input);
        var object = SystemMetaObject.forObject(input);
        var actual = bound.getParameterMappings().stream().map(mapping -> {
            String key = mapping.getProperty();
            return bound.hasAdditionalParameter(key) ? bound.getAdditionalParameter(key) : object.getValue(key);
        }).toList();
        assertEquals(Arrays.asList(expected), actual);
        return bound.getSql().replaceAll("\\s+", " ").trim();
    }
}
