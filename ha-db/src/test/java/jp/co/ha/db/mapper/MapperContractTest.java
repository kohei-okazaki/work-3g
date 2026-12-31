package jp.co.ha.db.mapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.*;

import java.io.ObjectStreamClass;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.ibatis.builder.BuilderException;
import org.apache.ibatis.executor.keygen.Jdbc3KeyGenerator;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.reflection.SystemMetaObject;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.data.domain.PageRequest;

import jp.co.ha.db.entity.ApiLog;
import jp.co.ha.db.entity.BmiRangeMt;
import jp.co.ha.db.entity.DashboardUserInfo;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.HealthInfoFileSetting;
import jp.co.ha.db.entity.InquiryManagement;
import jp.co.ha.db.entity.InquiryStatusMt;
import jp.co.ha.db.entity.InquiryTypeMt;
import jp.co.ha.db.entity.NewsInfo;
import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.db.entity.RootRoleMt;
import jp.co.ha.db.entity.RootUserNoteInfo;
import jp.co.ha.db.entity.RootUserRoleDetailMt;
import jp.co.ha.db.entity.RootUserRoleMngMt;
import jp.co.ha.db.entity.UserHealthGoal;
import jp.co.ha.db.entity.UserRecoveryToken;

import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;

import jp.co.ha.common.db.SelectOption.SortType;

/**
 * テーブル別Mapperとエンティティ間の主キー、検索条件、戻り値の対応を検証する。
 *
 * @version 1.0.0
 */
public class MapperContractTest {

    /**
     * 登録直後に採番値を利用するMapperの書き戻し先を検証する。
     *
     * @param mapper
     *     採番値を受け取るMapper
     * @param property
     *     主キーの格納先
     */
    @ParameterizedTest
    @MethodSource("generatedKeys")
    void returnsGeneratedIdToPrimaryKey(Class<?> mapper, String property) {
        var configuration = new Configuration();
        configuration.addMapper(mapper);
        var insert = configuration.getMappedStatement(mapper.getName() + ".insert");
        assertInstanceOf(Jdbc3KeyGenerator.class, insert.getKeyGenerator());
        assertArrayEquals(new String[] { property }, insert.getKeyProperties());
    }

    /** 分析用8表の所有者・試行・枠に必要な公開メソッドとXMLのSQL IDを照合する。 */
    @Test
    void exposesAiHealthStatements() {
        assertStatements(AiHealthAnalysisConsentMapper.class,
                Set.of("find", "lock", "insert", "renew", "stop", "changeSchedule", "findScheduled",
                        "deleteWithdrawn"));
        assertStatements(AiHealthAnalysisMapper.class,
                Set.of("insert", "lockDuplicate", "lockAttempt", "findState", "retry", "succeed", "recordFailure",
                        "findExpiredAttempts", "findLatest", "findDetail", "countHistory", "findHistory",
                        "invalidatePeriod", "eraseWithdrawn", "eraseExpired", "deleteExpired", "invalidateGoals",
                        "lockState", "findVisibleState", "findProcessing", "findPurgeOwners", "findUnfinished",
                        "matchesInput"));
        assertStatements(AiHealthAnalysisMonthMapper.class,
                Set.of("insert", "lock", "changePolicy", "reserve", "settle", "deleteExpired"));
        assertStatements(AiHealthAnalysisUserDayMapper.class,
                Set.of("ensure", "find", "reserve", "settle", "deleteExpired"));
        assertStatements(AiHealthAnalysisDayMapper.class,
                Set.of("ensure", "find", "reserve", "settle", "deleteExpired"));
        assertStatements(AiHealthAnalysisJobMapper.class,
                Set.of("insert", "lock", "resume", "claim", "releaseClaim", "saveProgress", "deleteExpired"));
        assertStatements(AiHealthAnalysisSlotMapper.class,
                Set.of("lock", "acquire", "release", "releaseExpired"));
        assertStatements(AiHealthAnalysisUsageMapper.class,
                Set.of("reserve", "find", "authorize", "hold", "settle", "release", "summarizeUser",
                        "summarizeSystem", "deleteExpired"));
    }

    /** 列と方向は許可リストを通し、ページ条件をバインドする。 */
    @Test
    void validatesOrderingAndBindsPage() {
        var configuration = new Configuration();
        configuration.addMapper(ApiLogMapper.class);
        var select = configuration.getMappedStatement(ApiLogMapper.class.getName() + ".findActive");
        var option = new SelectOptionBuilder().orderBy("REG_DATE", SortType.DESC)
                .orderBy("SEQ_API_LOG_ID", SortType.ASC).limit(3).pageable(PageRequest.of(1, 10)).build();
        var bound = select.getBoundSql(Map.of("option", option));
        assertTrue(normalize(bound.getSql()).endsWith(
                "WHERE DELETE_FLAG = FALSE ORDER BY REG_DATE DESC, SEQ_API_LOG_ID ASC LIMIT ?, ?"));
        assertEquals(List.of("option.pageable.offset", "option.pageable.pageSize"),
                bound.getParameterMappings().stream().map(ParameterMapping::getProperty).toList());
        for (String invalid : List.of("UNKNOWN", "SEQ_USER_ID", "REG_DATE SIDEWAYS", "REG_DATE DESC,UNKNOWN",
                "REG_DATE ASC EXTRA", "REG_DATE ASC,")) {
            var input = new SelectOptionBuilder().orderBy(invalid, SortType.ASC).build();
            assertThrows(BuilderException.class, () -> select.getBoundSql(Map.of("option", input)));
        }
    }

    /**
     * 単表Entityを使用しないMapperも公開メソッドとSQLを照合する。
     */
    @Test
    void exposesOnlyRequiredBatchAndRecoveryStatements() {
        assertStatements(BatchJobExecutionMapper.class,
                Set.of("selectPageable", "count", "selectByCreateTime", "countFailedBetween", "findRecentExecutions"));
        assertStatements(UserRecoveryMailRequestMapper.class,
                Set.of("enqueue", "lockNextRequest", "markSending", "retry", "deleteRequest",
                        "deleteExpiredSending", "deleteExpiredPending"));
        var configuration = assertStatements(UserRecoveryThrottleMapper.class,
                Set.of("countAttempt", "getAttempts", "currentUtcTime", "releaseAttempt", "deleteExpiredThrottle"));
        String prefix = UserRecoveryThrottleMapper.class.getName() + ".";
        var time = configuration.getMappedStatement(prefix + "currentUtcTime");
        assertEquals(LocalDateTime.class, time.getResultMaps().getFirst().getType());
        assertTrue(time.isFlushCacheRequired());
        var args = Map.of("action", "LOGIN_IP", "key", new byte[32], "window", LocalDateTime.now());
        var release = configuration.getMappedStatement(prefix + "releaseAttempt").getBoundSql(args);
        assertEquals(List.of("action", "key", "window"),
                release.getParameterMappings().stream().map(ParameterMapping::getProperty).toList());
        assertSame(args, release.getParameterObject());
        assertTrue(release.getSql().replaceAll("\\s+", " ").contains(
                "WHERE ACTION_NAME = ? AND KEY_DIGEST = ? AND WINDOW_START = ? AND ATTEMPTS > 0"));
    }

    /**
     * テーブルごとに業務で必要なメソッドとSQLの組だけを公開し、更新・削除条件を固定する。
     *
     * @param mapper
     *     対象Mapper
     * @param entity
     *     テーブルのEntity
     * @param column
     *     主キー列
     * @param property
     *     主キープロパティ
     * @param expected
     *     業務とBatchが使用するSQL ID
     * @throws ReflectiveOperationException
     *     Entityの生成に失敗した場合
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("mapperContracts")
    void exposesRequiredStatements(Class<?> mapper, Class<?> entity, String column,
            String property, Set<String> expected) throws ReflectiveOperationException {
        assertEquals(Object.class, entity.getSuperclass());
        var field = entity.getDeclaredField(property);
        assertEquals(field.getType(), ObjectStreamClass.lookup(entity).getField(property).getType());
        var result = SystemMetaObject.forObject(entity.getConstructor().newInstance());
        Object value = result.getSetterType(property) == String.class ? "10" : 42L;
        result.setValue(property, value);
        assertEquals(value, result.getValue(property));

        var configuration = assertStatements(mapper, expected);
        String namespace = mapper.getName() + ".";
        for (String method : expected) {
            var statement = configuration.getMappedStatement(namespace + method);
            if (method.contains("ByPrimaryKey")) {
                Object parameter = method.startsWith("update") ? result.getOriginalObject() : Map.of(property, value);
                var bound = statement.getBoundSql(parameter);
                assertTrue(normalize(bound.getSql()).endsWith("WHERE " + column + " = ?"), bound.getSql());
                assertEquals(property, bound.getParameterMappings().getLast().getProperty());
            }
            if (!statement.getResultMaps().isEmpty() && statement.getResultMaps().getFirst().getType() == entity) {
                var resultMap = statement.getResultMaps().getFirst();
                assertEquals(entity, resultMap.getType());
                var id = resultMap.getIdResultMappings().getFirst();
                assertEquals(property, id.getProperty());
                assertEquals(column, id.getColumn());
            }
        }
    }

    /** 全列登録・更新では未指定の備考もNULLとして渡し、部分更新では更新対象から外す。 */
    @Test
    void preservesNullHandlingForUserWrites() {
        var configuration = new Configuration();
        configuration.addMapper(DashboardUserInfoMapper.class);
        String namespace = DashboardUserInfoMapper.class.getName() + ".";
        var user = new DashboardUserInfo();
        user.setSeqUserId(42L);
        user.setDeleteFlag(false);
        var now = LocalDateTime.of(2026, 1, 1, 0, 0);
        user.setUpdateDate(now);
        var row = SystemMetaObject.forObject(user);
        for (String method : List.of("insert", "updateByPrimaryKey")) {
            var bound = configuration.getMappedStatement(namespace + method).getBoundSql(user);
            var properties = bound.getParameterMappings().stream().map(ParameterMapping::getProperty).toList();
            var values = properties.stream().map(row::getValue).toList();
            assertNull(values.get(properties.indexOf("remarks")));
            assertEquals(false, values.get(properties.indexOf("deleteFlag")));
            assertEquals(now, values.get(properties.indexOf("updateDate")));
            assertEquals(42L, method.equals("insert") ? values.getFirst() : values.getLast());
        }
        var login = configuration.getMappedStatement(namespace + "findLoginVersion").getBoundSql(null);
        assertEquals(List.of("seqUserId", "passwordHash", "encryptedAddress"),
                login.getParameterMappings().stream().map(ParameterMapping::getProperty).toList());
        var patch = configuration.getMappedStatement(namespace + "updateByPrimaryKeySelective").getBoundSql(user);
        assertEquals("UPDATE DASHBOARD_USER_INFO SET RECOVERY_VERSION = RECOVERY_VERSION + CASE WHEN "
                + "DELETE_FLAG != ? THEN 1 ELSE 0 END, DELETE_FLAG = ?, UPDATE_DATE = ? WHERE SEQ_USER_ID = ?",
                normalize(patch.getSql()));
        assertEquals(List.of(false, false, now, 42L), patch.getParameterMappings().stream()
                .map(ParameterMapping::getProperty).map(row::getValue).toList());
    }

    /** 権限管理の登録では未採番の主キーと更新・登録日時をSQLの列順で渡す。 */
    @Test
    void bindsRoleManagementInsertInColumnOrder() {
        var configuration = new Configuration();
        configuration.addMapper(RootUserRoleMngMtMapper.class);
        var role = new RootUserRoleMngMt();
        var created = LocalDateTime.of(2026, 1, 1, 0, 0);
        role.setRegDate(created);
        role.setUpdateDate(created.plusHours(1));
        var insert = configuration.getMappedStatement(RootUserRoleMngMtMapper.class.getName() + ".insert");
        var values = SystemMetaObject.forObject(role);
        assertEquals(Arrays.asList(null, created.plusHours(1), created), insert.getBoundSql(role)
                .getParameterMappings().stream().map(binding -> values.getValue(binding.getProperty())).toList());
    }

    /** ファイル設定の主キー検索がユーザIDだけをバインドすることを確認する。 */
    @Test
    void bindsFileSettingSeqUserId() {
        var configuration = new Configuration();
        configuration.addMapper(HealthInfoFileSettingMapper.class);
        var key = Map.of("seqUserId", 42L);
        var bound = configuration.getMappedStatement(
                HealthInfoFileSettingMapper.class.getName() + ".selectByPrimaryKey").getBoundSql(key);
        assertEquals(List.of("seqUserId"), bound.getParameterMappings().stream()
                .map(ParameterMapping::getProperty).toList());
        assertEquals(42L, SystemMetaObject.forObject(bound.getParameterObject()).getValue("seqUserId"));
    }

    /** 所有者、用途、有効期限、ダイジェストのバインド順を実際のXMLで確認する。 */
    @Test
    void scopesHealthApiKeys() {
        var configuration = new Configuration();
        configuration.addMapper(HealthApiKeyMapper.class);
        String prefix = HealthApiKeyMapper.class.getName() + ".";
        for (boolean external : List.of(true, false)) {
            var parameters = Map.of("digest", new byte[32], "seqUserId", 4L, "external", external,
                    "workoutAllowed", external, "nutritionAllowed", external);
            var insert = configuration.getMappedStatement(prefix + "insert").getBoundSql(parameters);
            assertTrue(insert.getSql().contains(external ? "INTERVAL 90 DAY" : "INTERVAL 60 SECOND"));
            var lookup = configuration.getMappedStatement(prefix + "findWorkoutDigest").getBoundSql(parameters);
            assertTrue(normalize(lookup.getSql()).contains("K.EXTERNAL_KEY = TRUE AND K.WORKOUT_ALLOWED = TRUE"));
            assertTrue(normalize(lookup.getSql()).contains("U.RECOVERY_VERSION = K.RECOVERY_VERSION"));
            assertTrue(normalize(lookup.getSql()).contains("K.EXPIRES_AT > UTC_TIMESTAMP(6)"));
            var nutrition = configuration.getMappedStatement(prefix + "findNutritionDigest").getBoundSql(parameters);
            String sql = normalize(nutrition.getSql());
            assertTrue(sql.contains("K.EXTERNAL_KEY = TRUE AND K.NUTRITION_ALLOWED = TRUE"));
            assertTrue(sql.contains("U.RECOVERY_VERSION = K.RECOVERY_VERSION"));
            assertTrue(sql.contains("K.EXPIRES_AT > UTC_TIMESTAMP(6)"));
            assertTrue(sql.contains("U.DELETE_FLAG = FALSE"));
            assertEquals(List.of("digest", "workoutAllowed", "nutritionAllowed", "seqUserId"),
                    insert.getParameterMappings().stream()
                    .map(ParameterMapping::getProperty).toList());
            var consume = configuration.getMappedStatement(prefix + "consumeRegistration").getBoundSql(parameters);
            assertTrue(consume.getSql().contains("EXTERNAL_KEY IS NULL"));
            assertTrue(consume.getSql().contains("EXPIRES_AT > UTC_TIMESTAMP(6)"));
            assertEquals(List.of("digest", "seqUserId", "seqUserId"), consume.getParameterMappings().stream()
                    .map(ParameterMapping::getProperty).toList());
        }
    }

    /**
     * 採番値を取得する登録SQLを列挙する。
     *
     * @return Mapperと主キーの組
     */
    private static Stream<Arguments> generatedKeys() {
        return Stream.of(
                arguments(AiHealthAnalysisMapper.class, "analysisId"),
                arguments(DashboardUserInfoMapper.class, "seqUserId"),
                arguments(ExerciseMtMapper.class, "exerciseId"),
                arguments(WorkoutMapper.class, "workoutId"),
                arguments(HealthInfoMapper.class, "seqHealthInfoId"),
                arguments(NewsInfoMapper.class, "seqNewsInfoId"),
                arguments(RootLoginInfoMapper.class, "seqRootLoginInfoId"),
                arguments(RootUserNoteInfoMapper.class, "seqRootUserNoteInfoId"),
                arguments(RootUserRoleMngMtMapper.class, "seqRootUserRoleMngMtId"));
    }

    /**
     * 公開メソッドとXMLのステートメントが必要な操作と一致することを確認する。
     *
     * @param mapper
     *     対象Mapper
     * @param expected
     *     必要な操作
     * @return XMLを読み込んだ設定
     */
    private Configuration assertStatements(Class<?> mapper, Set<String> expected) {
        var configuration = new Configuration();
        configuration.addMapper(mapper);
        String namespace = mapper.getName() + ".";
        assertEquals(expected, Arrays.stream(mapper.getDeclaredMethods())
                .map(method -> method.getName()).collect(Collectors.toSet()));
        assertEquals(expected, configuration.getMappedStatementNames().stream()
                .filter(id -> id.startsWith(namespace))
                .map(id -> id.substring(namespace.length())).collect(Collectors.toSet()));
        return configuration;
    }

    /**
     * 全テーブル別Mapperの主キーと条件式の対応を明示する。
     *
     * @return Mapper、Entity、主キー情報および必要なSQL ID
     */
    private static Stream<Arguments> mapperContracts() {
        return Stream.of(
                arguments(ApiLogMapper.class, ApiLog.class,
                        "SEQ_API_LOG_ID", "seqApiLogId",
                        Set.of("insert", "selectByRegDate", "countActive",
                                "findActive", "deleteExpired", "countActiveErrorsBetween",
                                "selectDailyRequestCounts", "findRecentErrors")),
                arguments(BmiRangeMtMapper.class, BmiRangeMt.class,
                        "SEQ_BMI_RANGE_MT_ID", "seqBmiRangeMtId",
                        Set.of("findActive")),
                arguments(HealthInfoFileSettingMapper.class, HealthInfoFileSetting.class,
                        "SEQ_USER_ID", "seqUserId",
                        Set.of("selectByPrimaryKey", "insert", "updateByPrimaryKey")),
                arguments(HealthInfoMapper.class, HealthInfo.class,
                        "SEQ_HEALTH_INFO_ID", "seqHealthInfoId",
                        Set.of("insert", "updateByPrimaryKeySelective", "selectByHealthInfoRegDate",
                                "selectDailyHealthInfoCounts", "findActiveInPeriod", "countActiveInPeriod",
                                "findActiveByIdAndUser", "countActive", "findActiveBySeqUserId",
                                "findDailyMeasurements", "findAnalysisMeasurements", "countActiveRegisteredBetween",
                                "lockMeasurement",
                                "findLatestActiveBySeqUserId", "findPreviousActiveBySeqUserId", "findActiveDetail",
                                "findActiveDetails")),
                arguments(InquiryManagementMapper.class, InquiryManagement.class,
                        "SEQ_INQUIRY_MNG_ID", "seqInquiryMngId",
                        Set.of("insert", "updateByPrimaryKeySelective", "countActive",
                                "countActiveByStatuses", "findActiveDetails", "findRecentActive")),
                arguments(InquiryStatusMtMapper.class, InquiryStatusMt.class,
                        "INQUIRY_STATUS", "inquiryStatus",
                        Set.of("findActive")),
                arguments(InquiryTypeMtMapper.class, InquiryTypeMt.class,
                        "INQUIRY_TYPE", "inquiryType",
                        Set.of("findActive")),
                arguments(NewsInfoMapper.class, NewsInfo.class,
                        "SEQ_NEWS_INFO_ID", "seqNewsInfoId",
                        Set.of("deleteByPrimaryKey", "insert", "updateByPrimaryKeySelective",
                                "countActive", "findActiveById", "findActive")),
                arguments(RootLoginInfoMapper.class, RootLoginInfo.class,
                        "SEQ_ROOT_LOGIN_INFO_ID", "seqRootLoginInfoId",
                        Set.of("insert", "updateByPrimaryKeySelective", "findActiveById",
                                "findActiveWithRoles")),
                arguments(RootRoleMtMapper.class, RootRoleMt.class,
                        "SEQ_ROOT_ROLE_MT_ID", "seqRootRoleMtId",
                        Set.of("findActive")),
                arguments(RootUserNoteInfoMapper.class, RootUserNoteInfo.class,
                        "SEQ_ROOT_USER_NOTE_INFO_ID", "seqRootUserNoteInfoId",
                        Set.of("insert", "updateByPrimaryKeySelective", "countActive",
                                "findActiveById", "findActiveByLoginId")),
                arguments(RootUserRoleDetailMtMapper.class, RootUserRoleDetailMt.class,
                        "SEQ_ROOT_USER_ROLE_DETAIL_MT_ID", "seqRootUserRoleDetailMtId",
                        Set.of("deleteByRoleManagementId", "insert")),
                arguments(RootUserRoleMngMtMapper.class, RootUserRoleMngMt.class,
                        "SEQ_ROOT_USER_ROLE_MNG_MT_ID", "seqRootUserRoleMngMtId",
                        Set.of("insert")),
                arguments(UserHealthGoalMapper.class, UserHealthGoal.class,
                        "SEQ_HEALTH_GOAL_ID", "seqHealthGoalId",
                        Set.of("insert", "updateByPrimaryKey", "findActiveBySeqUserId")),
                arguments(DashboardUserInfoMapper.class, DashboardUserInfo.class,
                        "SEQ_USER_ID", "seqUserId",
                        Set.of("insert", "updateByPrimaryKeySelective", "updateByPrimaryKey",
                                "selectUserByRegDate", "countActive", "findActiveById",
                                "findApiUsableById", "findActiveByMailAddress", "countActiveByMailAddress",
                                "deleteExpired", "findActiveDetail", "findActiveDetails",
                                "selectAnalysisTarget", "findByAddress", "findActiveDashboardUser",
                                "lockActiveDashboardUser", "lockActiveSeqUserId", "lockDeleteFlag",
                                "findLoginVersion", "findCurrentVersion",
                                "resetPassword")),
                arguments(UserRecoveryTokenMapper.class, UserRecoveryToken.class,
                        "SEQ_USER_RECOVERY_TOKEN_ID", "seqUserRecoveryTokenId",
                        Set.of("insert", "findActiveByUserAndToken", "insertToken",
                                "findValidTokenByDigest", "findValidToken", "lockToken",
                                "consumeToken", "revokeUnsentToken", "deleteExpiredTokens")));
    }

    /**
     * Mapper XMLの改行と大文字小文字の差を取り除く。
     *
     * @param sql
     *     MyBatisが組み立てたSQL
     * @return 比較に使うSQL
     */
    private String normalize(String sql) {
        return sql.replaceAll("\\s+", " ").strip().toUpperCase(Locale.ROOT);
    }
}
