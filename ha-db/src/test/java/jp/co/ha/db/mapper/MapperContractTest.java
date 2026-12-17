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
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.ibatis.builder.BuilderException;
import org.apache.ibatis.executor.keygen.Jdbc3KeyGenerator;
import org.apache.ibatis.executor.keygen.SelectKeyGenerator;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.reflection.SystemMetaObject;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.data.domain.PageRequest;

import jp.co.ha.db.entity.BaseExample;
import jp.co.ha.db.entity.ApiLog;
import jp.co.ha.db.entity.ApiLogExample;
import jp.co.ha.db.entity.BmiRangeMt;
import jp.co.ha.db.entity.BmiRangeMtExample;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.HealthInfoExample;
import jp.co.ha.db.entity.HealthInfoFileSetting;
import jp.co.ha.db.entity.InquiryManagement;
import jp.co.ha.db.entity.InquiryManagementExample;
import jp.co.ha.db.entity.InquiryStatusMt;
import jp.co.ha.db.entity.InquiryStatusMtExample;
import jp.co.ha.db.entity.InquiryTypeMt;
import jp.co.ha.db.entity.InquiryTypeMtExample;
import jp.co.ha.db.entity.NewsInfo;
import jp.co.ha.db.entity.NewsInfoExample;
import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.db.entity.RootLoginInfoExample;
import jp.co.ha.db.entity.RootRoleMt;
import jp.co.ha.db.entity.RootRoleMtExample;
import jp.co.ha.db.entity.RootUserNoteInfo;
import jp.co.ha.db.entity.RootUserNoteInfoExample;
import jp.co.ha.db.entity.RootUserRoleDetailMt;
import jp.co.ha.db.entity.RootUserRoleMngMt;
import jp.co.ha.db.entity.User;
import jp.co.ha.db.entity.UserExample;
import jp.co.ha.db.entity.UserHealthGoal;
import jp.co.ha.db.entity.UserHealthGoalExample;
import jp.co.ha.db.entity.UserRecoveryToken;
import jp.co.ha.db.entity.UserRecoveryTokenExample;

/**
 * テーブル別Mapperとエンティティ間の主キー、検索条件、戻り値の対応を検証する。
 *
 * @version 1.0.0
 */
public class MapperContractTest {

    /** 条件一覧からの書き換えを防ぎ、条件メソッドによる追加と初期化は一覧にも反映する。 */
    @Test
    void exposesReadOnlyViewsOfCriteria() {
        var example = new HealthInfoExample();
        var groups = example.getOredCriteria();
        var criteria = example.createCriteria().andSeqUserIdEqualTo(1L);
        var values = criteria.getAllCriteria();
        assertEquals(List.of(criteria), groups);
        assertThrows(UnsupportedOperationException.class, groups::clear);
        assertThrows(UnsupportedOperationException.class, values::clear);
        assertThrows(UnsupportedOperationException.class, criteria.getCriteria()::clear);
        criteria.andDeleteFlagEqualTo(false);
        assertEquals(2, values.size());
        example.clear();
        assertTrue(groups.isEmpty());
    }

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
        if (mapper == RootLoginInfoMapper.class) {
            // 管理者登録は明示的なselectKeyがJDBCの採番値取得より優先される。
            assertInstanceOf(SelectKeyGenerator.class, insert.getKeyGenerator());
            var key = configuration.getMappedStatement(insert.getId() + SelectKeyGenerator.SELECT_KEY_SUFFIX);
            assertEquals("SELECT @@IDENTITY", normalize(key.getBoundSql(null).getSql()));
            assertArrayEquals(new String[] { property }, key.getKeyProperties());
        } else {
            assertInstanceOf(Jdbc3KeyGenerator.class, insert.getKeyGenerator());
        }
        assertArrayEquals(new String[] { property }, insert.getKeyProperties());
    }

    /**
     * 採番値を取得する登録SQLを列挙する。
     *
     * @return Mapperと主キーの組
     */
    private static Stream<Arguments> generatedKeys() {
        return Stream.of(
                arguments(UserMapper.class, "seqUserId"),
                arguments(HealthInfoMapper.class, "seqHealthInfoId"),
                arguments(RootLoginInfoMapper.class, "seqRootLoginInfoId"),
                arguments(RootUserRoleMngMtMapper.class, "seqRootUserRoleMngMtId"));
    }

    /** APIログの複合条件、空の条件群、並び順とページ指定の優先順位を検証する。 */
    @Test
    void groupsApiLogFiltersBeforeOrderingAndPaging() {
        var configuration = new Configuration();
        configuration.addMapper(ApiLogMapper.class);
        var select = configuration.getMappedStatement(ApiLogMapper.class.getName() + ".selectByExample");
        var example = new ApiLogExample();
        var start = LocalDateTime.of(2026, 1, 1, 0, 0);
        example.createCriteria().andApiNameIn(List.of("read", "write"))
                .andRegDateBetween(start, start.plusDays(1));
        example.or();
        example.or().andDetailIsNull().andDeleteFlagEqualTo(false);
        example.setDistinct(true);
        example.setOrderByClause("REG_DATE DESC");
        example.setLimit(3);
        example.setPageable(PageRequest.of(1, 10));

        var bound = select.getBoundSql(example);
        String query = normalize(bound.getSql()).replace(" ", "");
        assertTrue(query.startsWith("SELECTDISTINCT"), query);
        assertTrue(query.endsWith("WHERE(API_NAMEIN(?,?)ANDREG_DATEBETWEEN?AND?)"
                + "OR(DETAILISNULLANDDELETE_FLAG=?)ORDERBYREG_DATEDESC,SEQ_API_LOG_IDDESCLIMIT?,?"), query);
        assertEquals(7, bound.getParameterMappings().size());

        example.clear();
        example.setPageable(null);
        var limited = select.getBoundSql(example);
        assertTrue(normalize(limited.getSql()).endsWith("FROM API_LOG LIMIT ?"));
        assertEquals(3, limited.getParameterMappings().getFirst().getValue());
    }

    /** 通常検索で、許可した列と方向だけを順序どおり使用する。 */
    @Test
    void validatesEverySortKeyBeforeRendering() {
        var configuration = new Configuration();
        configuration.addMapper(ApiLogMapper.class);
        var example = new ApiLogExample();
        var select = configuration.getMappedStatement(ApiLogMapper.class.getName() + ".selectByExample");
        example.setOrderByClause("REG_DATE DESC,SEQ_API_LOG_ID ASC");
        assertTrue(normalize(select.getBoundSql(example).getSql())
                .endsWith("ORDER BY REG_DATE DESC, SEQ_API_LOG_ID ASC"));
        for (String invalid : List.of("UNKNOWN ASC", "SEQ_USER_ID ASC", "REG_DATE SIDEWAYS",
                "REG_DATE DESC,UNKNOWN ASC", "REG_DATE ASC EXTRA", "REG_DATE ASC,")) {
            example.setOrderByClause(invalid);
            assertThrows(BuilderException.class, () -> select.getBoundSql(example));
        }
    }

    /** Mapperを直接呼ぶ場合も、Exampleの定義にない列・演算子はSQLに展開しない。 */
    @Test
    void rejectsUnrecognizedCriteriaAtTheSqlBoundary() {
        var configuration = new Configuration();
        configuration.addMapper(ApiLogMapper.class);
        var count = configuration.getMappedStatement(ApiLogMapper.class.getName() + ".countByExample");
        for (String invalid : List.of("SEQ_USER_ID =", "REG_DATE invalid", "API_NAME = EXTRA")) {
            var criterion = Map.of("condition", invalid, "singleValue", true, "value", "test");
            var group = Map.of("valid", true, "criteria", List.of(criterion));
            var parameters = Map.of("oredCriteria", List.of(group));
            assertThrows(BuilderException.class, () -> count.getBoundSql(parameters));
        }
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

        var configuration = new Configuration();
        configuration.addMapper(mapper);
        String namespace = mapper.getName() + ".";
        assertEquals(expected, Arrays.stream(mapper.getDeclaredMethods())
                .map(method -> method.getName()).collect(Collectors.toSet()));
        assertEquals(expected, configuration.getMappedStatementNames().stream()
                .filter(id -> id.startsWith(namespace) && !id.endsWith(SelectKeyGenerator.SELECT_KEY_SUFFIX))
                .map(id -> id.substring(namespace.length())).collect(Collectors.toSet()));

        for (String method : expected) {
            var statement = configuration.getMappedStatement(namespace + method);
            if (method.contains("ByPrimaryKey")) {
                Object parameter = method.startsWith("update") ? result.getOriginalObject() : Map.of(property, value);
                var bound = statement.getBoundSql(parameter);
                assertTrue(normalize(bound.getSql()).endsWith("WHERE " + column + " = ?"), bound.getSql());
                assertEquals(property, bound.getParameterMappings().getLast().getProperty());
            }
            if (method.equals("selectByExample") || method.equals("selectByPrimaryKey")) {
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
        configuration.addMapper(UserMapper.class);
        String namespace = UserMapper.class.getName() + ".";
        var user = new User();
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
        var patch = configuration.getMappedStatement(namespace + "updateByPrimaryKeySelective").getBoundSql(user);
        assertEquals("UPDATE USER SET DELETE_FLAG = ?, UPDATE_DATE = ? WHERE SEQ_USER_ID = ?",
                normalize(patch.getSql()));
        assertEquals(List.of(false, now, 42L), patch.getParameterMappings().stream()
                .map(ParameterMapping::getValue).toList());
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
    void bindsFileSettingUserId() {
        var configuration = new Configuration();
        configuration.addMapper(HealthInfoFileSettingMapper.class);
        var key = Map.of("seqUserId", 42L);
        var bound = configuration.getMappedStatement(
                HealthInfoFileSettingMapper.class.getName() + ".selectByPrimaryKey").getBoundSql(key);
        assertEquals(List.of("seqUserId"), bound.getParameterMappings().stream()
                .map(ParameterMapping::getProperty).toList());
        assertEquals(42L, SystemMetaObject.forObject(bound.getParameterObject()).getValue("seqUserId"));
    }

    /**
     * 条件検索または件数取得で主キーの比較値がバインドされることを検証する。
     *
     * @param mapper
     *     対象Mapper
     * @param example
     *     主キーの等値条件
     * @param column
     *     主キー列
     * @param value
     *     比較値
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("exampleContracts")
    void bindsExampleCriteria(Class<?> mapper, BaseExample example, String column, Object value) {
        var configuration = new Configuration();
        configuration.addMapper(mapper);
        String method = mapper == InquiryManagementMapper.class ? "countByExample" : "selectByExample";
        var bound = configuration.getMappedStatement(mapper.getName() + "." + method).getBoundSql(example);
        assertTrue(normalize(bound.getSql()).matches(".* WHERE \\( ?" + column + " = \\? ?\\).*"), bound.getSql());
        var criterion = bound.getParameterMappings().getFirst();
        assertTrue(criterion.hasValue());
        assertEquals(value, criterion.getValue());
    }

    /**
     * 共通の検索オプションでページングを優先し、空のオプションではLIMITを付けないことを確認する。
     */
    @Test
    void bindsPageableBeforeExplicitLimit() {
        Configuration configuration = new Configuration();
        configuration.addMapper(HealthInfoMapper.class);
        var select = configuration.getMappedStatement(HealthInfoMapper.class.getName() + ".selectByExample");
        BaseExample example = new HealthInfoExample();
        assertThrows(IllegalArgumentException.class, () -> example.setLimit(-1));
        assertFalse(normalize(select.getBoundSql(example).getSql()).contains(" LIMIT "));

        example.setLimit(5);
        var limited = select.getBoundSql(example);
        assertTrue(normalize(limited.getSql()).endsWith("LIMIT ?"));
        assertEquals(5, limited.getParameterMappings().getFirst().getValue());

        example.setPageable(PageRequest.of(2, 10));
        var paged = select.getBoundSql(example);
        assertTrue(normalize(paged.getSql()).endsWith("LIMIT ?, ?"));
        assertEquals(List.of("pageable.offset", "pageable.pageSize"), paged.getParameterMappings()
                .stream().map(ParameterMapping::getProperty).toList());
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
                        Set.of("countByExample", "insert", "selectByExample", "selectByRegDate")),
                arguments(BmiRangeMtMapper.class, BmiRangeMt.class,
                        "SEQ_BMI_RANGE_MT_ID", "seqBmiRangeMtId",
                        Set.of("selectByExample")),
                arguments(HealthInfoFileSettingMapper.class, HealthInfoFileSetting.class,
                        "SEQ_USER_ID", "seqUserId",
                        Set.of("insert", "selectByPrimaryKey", "updateByPrimaryKey")),
                arguments(HealthInfoMapper.class, HealthInfo.class,
                        "SEQ_HEALTH_INFO_ID", "seqHealthInfoId",
                        Set.of("countByExample", "insert", "selectByExample", "updateByPrimaryKeySelective", "selectByHealthInfoRegDate", "selectDailyHealthInfoCounts")),
                arguments(InquiryManagementMapper.class, InquiryManagement.class,
                        "SEQ_INQUIRY_MNG_ID", "seqInquiryMngId",
                        Set.of("countByExample", "insert", "updateByPrimaryKeySelective")),
                arguments(InquiryStatusMtMapper.class, InquiryStatusMt.class,
                        "INQUIRY_STATUS", "inquiryStatus",
                        Set.of("selectByExample")),
                arguments(InquiryTypeMtMapper.class, InquiryTypeMt.class,
                        "INQUIRY_TYPE", "inquiryType",
                        Set.of("selectByExample")),
                arguments(NewsInfoMapper.class, NewsInfo.class,
                        "SEQ_NEWS_INFO_ID", "seqNewsInfoId",
                        Set.of("countByExample", "deleteByPrimaryKey", "insert", "selectByExample", "updateByPrimaryKeySelective")),
                arguments(RootLoginInfoMapper.class, RootLoginInfo.class,
                        "SEQ_ROOT_LOGIN_INFO_ID", "seqRootLoginInfoId",
                        Set.of("insert", "selectByExample", "updateByPrimaryKeySelective")),
                arguments(RootRoleMtMapper.class, RootRoleMt.class,
                        "SEQ_ROOT_ROLE_MT_ID", "seqRootRoleMtId",
                        Set.of("selectByExample")),
                arguments(RootUserNoteInfoMapper.class, RootUserNoteInfo.class,
                        "SEQ_ROOT_USER_NOTE_INFO_ID", "seqRootUserNoteInfoId",
                        Set.of("countByExample", "insert", "selectByExample", "updateByPrimaryKeySelective")),
                arguments(RootUserRoleDetailMtMapper.class, RootUserRoleDetailMt.class,
                        "SEQ_ROOT_USER_ROLE_DETAIL_MT_ID", "seqRootUserRoleDetailMtId",
                        Set.of("deleteByRoleManagementId", "insert")),
                arguments(RootUserRoleMngMtMapper.class, RootUserRoleMngMt.class,
                        "SEQ_ROOT_USER_ROLE_MNG_MT_ID", "seqRootUserRoleMngMtId",
                        Set.of("insert")),
                arguments(UserHealthGoalMapper.class, UserHealthGoal.class,
                        "SEQ_HEALTH_GOAL_ID", "seqHealthGoalId",
                        Set.of("insert", "selectByExample", "updateByPrimaryKey")),
                arguments(UserMapper.class, User.class,
                        "SEQ_USER_ID", "seqUserId",
                        Set.of("countByExample", "insert", "selectByExample", "updateByPrimaryKeySelective", "updateByPrimaryKey", "selectUserByRegDate")),
                arguments(UserRecoveryTokenMapper.class, UserRecoveryToken.class,
                        "SEQ_USER_RECOVERY_TOKEN_ID", "seqUserRecoveryTokenId",
                        Set.of("insert", "selectByExample")));
    }

    /**
     * Exampleを使用するテーブルの主キー条件を用意する。
     *
     * @return Mapper、条件、列名と比較値
     */
    private static Stream<Arguments> exampleContracts() {
        return Stream.of(
                example(ApiLogMapper.class, new ApiLogExample(), "SEQ_API_LOG_ID", 42L,
                        e -> e.createCriteria().andSeqApiLogIdEqualTo(42L)),
                example(BmiRangeMtMapper.class, new BmiRangeMtExample(), "SEQ_BMI_RANGE_MT_ID", 42L,
                        e -> e.createCriteria().andSeqBmiRangeMtIdEqualTo(42L)),
                example(HealthInfoMapper.class, new HealthInfoExample(), "SEQ_HEALTH_INFO_ID", 42L,
                        e -> e.createCriteria().andSeqHealthInfoIdEqualTo(42L)),
                example(InquiryManagementMapper.class, new InquiryManagementExample(), "SEQ_INQUIRY_MNG_ID", 42L,
                        e -> e.createCriteria().andSeqInquiryMngIdEqualTo(42L)),
                example(InquiryStatusMtMapper.class, new InquiryStatusMtExample(), "INQUIRY_STATUS", "10",
                        e -> e.createCriteria().andInquiryStatusEqualTo("10")),
                example(InquiryTypeMtMapper.class, new InquiryTypeMtExample(), "INQUIRY_TYPE", "10",
                        e -> e.createCriteria().andInquiryTypeEqualTo("10")),
                example(NewsInfoMapper.class, new NewsInfoExample(), "SEQ_NEWS_INFO_ID", 42L,
                        e -> e.createCriteria().andSeqNewsInfoIdEqualTo(42L)),
                example(RootLoginInfoMapper.class, new RootLoginInfoExample(), "SEQ_ROOT_LOGIN_INFO_ID", 42L,
                        e -> e.createCriteria().andSeqRootLoginInfoIdEqualTo(42L)),
                example(RootRoleMtMapper.class, new RootRoleMtExample(), "SEQ_ROOT_ROLE_MT_ID", 42L,
                        e -> e.createCriteria().andSeqRootRoleMtIdEqualTo(42L)),
                example(RootUserNoteInfoMapper.class, new RootUserNoteInfoExample(), "SEQ_ROOT_USER_NOTE_INFO_ID", 42L,
                        e -> e.createCriteria().andSeqRootUserNoteInfoIdEqualTo(42L)),
                example(UserHealthGoalMapper.class, new UserHealthGoalExample(), "SEQ_HEALTH_GOAL_ID", 42L,
                        e -> e.createCriteria().andSeqHealthGoalIdEqualTo(42L)),
                example(UserMapper.class, new UserExample(), "SEQ_USER_ID", 42L,
                        e -> e.createCriteria().andSeqUserIdEqualTo(42L)),
                example(UserRecoveryTokenMapper.class, new UserRecoveryTokenExample(), "SEQ_USER_RECOVERY_TOKEN_ID", 42L,
                        e -> e.createCriteria().andSeqUserRecoveryTokenIdEqualTo(42L)));
    }

    /**
     * 対応する型の条件メソッドで主キー条件を設定する。
     *
     * @param <E>
     *     Exampleの型
     * @param mapper
     *     対象Mapper
     * @param example
     *     条件の設定先
     * @param column
     *     主キー列
     * @param value
     *     比較値
     * @param apply
     *     条件設定処理
     * @return 条件検索の検証引数
     */
    private static <E extends BaseExample> Arguments example(Class<?> mapper, E example,
            String column, Object value, Consumer<E> apply) {
        apply.accept(example);
        return arguments(mapper, example, column, value);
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
