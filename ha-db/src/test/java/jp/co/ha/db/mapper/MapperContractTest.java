package jp.co.ha.db.mapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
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
import jp.co.ha.db.entity.ApiLogKey;
import jp.co.ha.db.entity.BmiRangeMt;
import jp.co.ha.db.entity.BmiRangeMtExample;
import jp.co.ha.db.entity.BmiRangeMtKey;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.HealthInfoExample;
import jp.co.ha.db.entity.HealthInfoFileSetting;
import jp.co.ha.db.entity.HealthInfoFileSettingExample;
import jp.co.ha.db.entity.HealthInfoFileSettingKey;
import jp.co.ha.db.entity.HealthInfoKey;
import jp.co.ha.db.entity.InquiryManagement;
import jp.co.ha.db.entity.InquiryManagementExample;
import jp.co.ha.db.entity.InquiryManagementKey;
import jp.co.ha.db.entity.InquiryStatusMt;
import jp.co.ha.db.entity.InquiryStatusMtExample;
import jp.co.ha.db.entity.InquiryStatusMtKey;
import jp.co.ha.db.entity.InquiryTypeMt;
import jp.co.ha.db.entity.InquiryTypeMtExample;
import jp.co.ha.db.entity.InquiryTypeMtKey;
import jp.co.ha.db.entity.NewsInfo;
import jp.co.ha.db.entity.NewsInfoExample;
import jp.co.ha.db.entity.NewsInfoKey;
import jp.co.ha.db.entity.RootLoginInfo;
import jp.co.ha.db.entity.RootLoginInfoExample;
import jp.co.ha.db.entity.RootLoginInfoKey;
import jp.co.ha.db.entity.RootRoleMt;
import jp.co.ha.db.entity.RootRoleMtExample;
import jp.co.ha.db.entity.RootRoleMtKey;
import jp.co.ha.db.entity.RootUserNoteInfo;
import jp.co.ha.db.entity.RootUserNoteInfoExample;
import jp.co.ha.db.entity.RootUserNoteInfoKey;
import jp.co.ha.db.entity.RootUserRoleDetailMt;
import jp.co.ha.db.entity.RootUserRoleDetailMtExample;
import jp.co.ha.db.entity.RootUserRoleDetailMtKey;
import jp.co.ha.db.entity.RootUserRoleMngMt;
import jp.co.ha.db.entity.RootUserRoleMngMtExample;
import jp.co.ha.db.entity.RootUserRoleMngMtKey;
import jp.co.ha.db.entity.User;
import jp.co.ha.db.entity.UserExample;
import jp.co.ha.db.entity.UserHealthGoal;
import jp.co.ha.db.entity.UserHealthGoalExample;
import jp.co.ha.db.entity.UserHealthGoalKey;
import jp.co.ha.db.entity.UserKey;
import jp.co.ha.db.entity.UserRecoveryToken;
import jp.co.ha.db.entity.UserRecoveryTokenExample;
import jp.co.ha.db.entity.UserRecoveryTokenKey;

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
                + "OR(DETAILISNULLANDDELETE_FLAG=?)ORDERBYREG_DATEDESCLIMIT?,?"), query);
        assertEquals(7, bound.getParameterMappings().size());

        example.clear();
        example.setPageable(null);
        var limited = select.getBoundSql(example);
        assertTrue(normalize(limited.getSql()).endsWith("FROM API_LOG LIMIT ?"));
        assertEquals(3, limited.getParameterMappings().getFirst().getValue());
    }

    /** 通常検索とRowBounds検索の両方で、許可した列と方向だけを順序どおり使用する。 */
    @Test
    void validatesEverySortKeyBeforeRendering() {
        var configuration = new Configuration();
        configuration.addMapper(ApiLogMapper.class);
        var example = new ApiLogExample();
        for (String method : List.of("selectByExample", "selectByExampleWithRowbounds")) {
            var select = configuration.getMappedStatement(ApiLogMapper.class.getName() + "." + method);
            example.setOrderByClause("REG_DATE DESC,SEQ_API_LOG_ID ASC");
            assertTrue(normalize(select.getBoundSql(example).getSql())
                    .endsWith("ORDER BY REG_DATE DESC, SEQ_API_LOG_ID ASC"));
            for (String invalid : List.of("UNKNOWN ASC", "SEQ_USER_ID ASC", "REG_DATE SIDEWAYS",
                    "REG_DATE DESC,UNKNOWN ASC", "REG_DATE ASC EXTRA", "REG_DATE ASC,")) {
                example.setOrderByClause(invalid);
                assertThrows(BuilderException.class, () -> select.getBoundSql(example));
            }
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
     * Mapperが主キーをプレースホルダーに束縛し、Entityへ結果を設定できることを確認する。
     *
     * @param mapper
     *     検証対象のMapper
     * @param entity
     *     検索結果の型
     * @param key
     *     主キー検索に渡す値保持オブジェクト
     * @param example
     *     主キー検索とは独立した条件検索用Example
     * @param property
     *     主キープロパティ
     * @param column
     *     主キー列
     * @param value
     *     主キーのサンプル値
     * @throws ReflectiveOperationException
     *     Entityの生成に失敗した場合
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("mapperContracts")
    void mapsPrimaryKeyAndGeneratedCriteria(Class<?> mapper, Class<?> entity, Object key,
            BaseExample example, String property, String column, Object value)
            throws ReflectiveOperationException {
        Configuration configuration = new Configuration();
        configuration.addMapper(mapper);
        String namespace = mapper.getName() + ".";

        // 空の条件群で WHERE が消える汎用書き込みは、XML から直接実行する経路も残さない。
        for (String method : List.of("deleteByExample", "updateByExample", "updateByExampleSelective")) {
            assertFalse(configuration.hasStatement(namespace + method), namespace + method);
        }
        for (String method : List.of("deleteByPrimaryKey", "updateByPrimaryKey", "updateByPrimaryKeySelective")) {
            var statement = configuration.getMappedStatement(namespace + method);
            var bound = statement.getBoundSql(entity.getConstructor().newInstance());
            assertTrue(normalize(bound.getSql()).endsWith("WHERE " + column + " = ?"), bound.getSql());
            assertEquals(property, bound.getParameterMappings().getLast().getProperty());
        }

        var keyBean = SystemMetaObject.forObject(key);
        keyBean.setValue(property, value);
        var primaryKey = configuration.getMappedStatement(namespace + "selectByPrimaryKey");
        var byKeySql = primaryKey.getBoundSql(key);
        assertTrue(normalize(byKeySql.getSql()).endsWith("WHERE " + column + " = ?"));
        assertEquals(List.of(property), byKeySql.getParameterMappings().stream()
                .map(ParameterMapping::getProperty).toList());
        assertEquals(value, keyBean.getValue(property));

        var resultMap = primaryKey.getResultMaps().getFirst();
        assertEquals(entity, resultMap.getType());
        var id = resultMap.getIdResultMappings().getFirst();
        assertEquals(property, id.getProperty());
        assertEquals(column, id.getColumn());
        var resultBean = SystemMetaObject.forObject(entity.getConstructor().newInstance());
        resultBean.setValue(id.getProperty(), value);
        assertEquals(value, resultBean.getValue(property));

        var byExample = configuration.getMappedStatement(namespace + "selectByExample");
        var byExampleSql = byExample.getBoundSql(example);
        assertTrue(normalize(byExampleSql.getSql()).matches(
                ".* WHERE \\( ?" + column + " = \\? ?\\).*"), byExampleSql.getSql());
        var criterion = byExampleSql.getParameterMappings().getFirst();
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
     * @return Mapper、Entity、Key、Exampleおよび主キー列の組
     */
    private static Stream<Arguments> mapperContracts() {
        return Stream.of(
                contract(ApiLogMapper.class, ApiLog.class, new ApiLogKey(), new ApiLogExample(),
                        "seqApiLogId", "SEQ_API_LOG_ID",
                        42L, (ApiLogExample example) ->
                                example.createCriteria().andSeqApiLogIdEqualTo(42L)),
                contract(BmiRangeMtMapper.class, BmiRangeMt.class, new BmiRangeMtKey(), new BmiRangeMtExample(),
                        "seqBmiRangeMtId", "SEQ_BMI_RANGE_MT_ID",
                        42L, (BmiRangeMtExample example) ->
                                example.createCriteria().andSeqBmiRangeMtIdEqualTo(42L)),
                contract(HealthInfoFileSettingMapper.class, HealthInfoFileSetting.class, new HealthInfoFileSettingKey(), new HealthInfoFileSettingExample(),
                        "seqUserId", "SEQ_USER_ID",
                        42L, (HealthInfoFileSettingExample example) ->
                                example.createCriteria().andSeqUserIdEqualTo(42L)),
                contract(HealthInfoMapper.class, HealthInfo.class, new HealthInfoKey(), new HealthInfoExample(),
                        "seqHealthInfoId", "SEQ_HEALTH_INFO_ID",
                        42L, (HealthInfoExample example) ->
                                example.createCriteria().andSeqHealthInfoIdEqualTo(42L)),
                contract(InquiryManagementMapper.class, InquiryManagement.class, new InquiryManagementKey(), new InquiryManagementExample(),
                        "seqInquiryMngId", "SEQ_INQUIRY_MNG_ID",
                        42L, (InquiryManagementExample example) ->
                                example.createCriteria().andSeqInquiryMngIdEqualTo(42L)),
                contract(InquiryStatusMtMapper.class, InquiryStatusMt.class, new InquiryStatusMtKey(), new InquiryStatusMtExample(),
                        "inquiryStatus", "INQUIRY_STATUS",
                        "10", (InquiryStatusMtExample example) ->
                                example.createCriteria().andInquiryStatusEqualTo("10")),
                contract(InquiryTypeMtMapper.class, InquiryTypeMt.class, new InquiryTypeMtKey(), new InquiryTypeMtExample(),
                        "inquiryType", "INQUIRY_TYPE",
                        "10", (InquiryTypeMtExample example) ->
                                example.createCriteria().andInquiryTypeEqualTo("10")),
                contract(NewsInfoMapper.class, NewsInfo.class, new NewsInfoKey(), new NewsInfoExample(),
                        "seqNewsInfoId", "SEQ_NEWS_INFO_ID",
                        42L, (NewsInfoExample example) ->
                                example.createCriteria().andSeqNewsInfoIdEqualTo(42L)),
                contract(RootLoginInfoMapper.class, RootLoginInfo.class, new RootLoginInfoKey(), new RootLoginInfoExample(),
                        "seqRootLoginInfoId", "SEQ_ROOT_LOGIN_INFO_ID",
                        42L, (RootLoginInfoExample example) ->
                                example.createCriteria().andSeqRootLoginInfoIdEqualTo(42L)),
                contract(RootRoleMtMapper.class, RootRoleMt.class, new RootRoleMtKey(), new RootRoleMtExample(),
                        "seqRootRoleMtId", "SEQ_ROOT_ROLE_MT_ID",
                        42L, (RootRoleMtExample example) ->
                                example.createCriteria().andSeqRootRoleMtIdEqualTo(42L)),
                contract(RootUserNoteInfoMapper.class, RootUserNoteInfo.class, new RootUserNoteInfoKey(), new RootUserNoteInfoExample(),
                        "seqRootUserNoteInfoId", "SEQ_ROOT_USER_NOTE_INFO_ID",
                        42L, (RootUserNoteInfoExample example) ->
                                example.createCriteria().andSeqRootUserNoteInfoIdEqualTo(42L)),
                contract(RootUserRoleDetailMtMapper.class, RootUserRoleDetailMt.class, new RootUserRoleDetailMtKey(), new RootUserRoleDetailMtExample(),
                        "seqRootUserRoleDetailMtId", "SEQ_ROOT_USER_ROLE_DETAIL_MT_ID",
                        42L, (RootUserRoleDetailMtExample example) ->
                                example.createCriteria().andSeqRootUserRoleDetailMtIdEqualTo(42L)),
                contract(RootUserRoleMngMtMapper.class, RootUserRoleMngMt.class, new RootUserRoleMngMtKey(), new RootUserRoleMngMtExample(),
                        "seqRootUserRoleMngMtId", "SEQ_ROOT_USER_ROLE_MNG_MT_ID",
                        42L, (RootUserRoleMngMtExample example) ->
                                example.createCriteria().andSeqRootUserRoleMngMtIdEqualTo(42L)),
                contract(UserHealthGoalMapper.class, UserHealthGoal.class, new UserHealthGoalKey(), new UserHealthGoalExample(),
                        "seqHealthGoalId", "SEQ_HEALTH_GOAL_ID",
                        42L, (UserHealthGoalExample example) ->
                                example.createCriteria().andSeqHealthGoalIdEqualTo(42L)),
                contract(UserMapper.class, User.class, new UserKey(), new UserExample(),
                        "seqUserId", "SEQ_USER_ID",
                        42L, (UserExample example) ->
                                example.createCriteria().andSeqUserIdEqualTo(42L)),
                contract(UserRecoveryTokenMapper.class, UserRecoveryToken.class, new UserRecoveryTokenKey(), new UserRecoveryTokenExample(),
                        "seqUserRecoveryTokenId", "SEQ_USER_RECOVERY_TOKEN_ID",
                        42L, (UserRecoveryTokenExample example) ->
                                example.createCriteria().andSeqUserRecoveryTokenIdEqualTo(42L)));
    }

    /**
     * 型ごとの条件メソッドで主キー条件を組み立て、共通テストに渡す。
     *
     * @param <E>
     *     Exampleの型
     * @param mapper
     *     検証対象のMapper
     * @param entity
     *     Mapperの検索結果型
     * @param key
     *     主キー検索に利用するKey
     * @param example
     *     条件検索用のExample
     * @param property
     *     主キープロパティ
     * @param column
     *     主キー列
     * @param value
     *     主キーのサンプル値
     * @param applyCriterion
     *     主キーの検索条件を設定する操作
     * @return Mapperの検証に必要な引数
     */
    private static <E extends BaseExample> Arguments contract(Class<?> mapper, Class<?> entity,
            Object key, E example, String property, String column, Object value,
            Consumer<E> applyCriterion) {
        applyCriterion.accept(example);
        return arguments(mapper, entity, key, example, property, column, value);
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
