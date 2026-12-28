package jp.co.ha.db.mapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.*;

import java.io.ObjectStreamClass;
import java.io.ObjectStreamField;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.ibatis.reflection.SystemMetaObject;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.type.JdbcType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import jp.co.ha.db.dto.CompositeUser;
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
import jp.co.ha.db.entity.UserHealthGoal;
import jp.co.ha.db.entity.UserRecoveryToken;

/**
 * Mapper XMLの列とJavaの行データの対応漏れや、同じ型の項目間の取り違えを検出する。
 *
 * @version 1.0.0
 */
public class MapperRowContractTest {

    /**
     * 全列を設定してから読み出し、別の列の設定で先に格納した値が失われないことを検証する。
     *
     * @param mapper
     *     検索を定義するMapper
     * @param statement
     *     全項目を取得するSQLのID
     * @param row
     *     検索結果の格納先
     */
    @ParameterizedTest(name = "{0}.{1}")
    @MethodSource("selectedRows")
    void mapsEveryColumnToItsOwnProperty(Class<?> mapper, String statement, Object row) {
        var configuration = new Configuration();
        configuration.addMapper(mapper);
        var result = configuration.getMappedStatement(mapper.getName() + "." + statement)
                .getResultMaps().getFirst();
        assertEquals(row.getClass(), result.getType());

        var bean = SystemMetaObject.forObject(row);
        LinkedHashMap<String, Object> expected = new LinkedHashMap<>();
        for (var mapping : result.getResultMappings()) {
            String column = mapping.getColumn();
            String property = row instanceof CompositeUser && "WEIGHT".equals(column)
                    ? "goalWeight" : bean.findProperty(column, true);
            assertNotNull(property, column);
            assertEquals(property, mapping.getProperty(), column);
            Object value = columnValue(mapping.getJdbcType(), expected.size() + 1);
            assertNull(expected.put(property, value), property);
            bean.setValue(mapping.getProperty(), value);
        }

        var fields = ObjectStreamClass.lookup(row.getClass()).getFields();
        assertEquals(Arrays.stream(fields).map(ObjectStreamField::getName).collect(Collectors.toSet()),
                expected.keySet());
        expected.forEach((property, value) -> assertEquals(value, bean.getValue(property), property));
    }

    /** 問い合わせ登録時に利用者と対応者、種別と状態、登録日時と更新日時を区別する。 */
    @Test
    void bindsInquiryInInsertColumnOrder() {
        var inquiry = new InquiryManagement();
        var created = LocalDateTime.of(2026, 1, 1, 0, 0);
        inquiry.setSeqInquiryMngId(10L);
        inquiry.setSeqUserId(20L);
        inquiry.setS3Key("fixture/key");
        inquiry.setInquiryStatus("01");
        inquiry.setInquiryType("02");
        inquiry.setTitle("テスト件名");
        inquiry.setDeleteFlag(false);
        inquiry.setRegDate(created);
        inquiry.setUpdateDate(created.plusMinutes(5));
        inquiry.setResponderLoginId(30L);

        assertInsert(InquiryManagementMapper.class, inquiry,
                List.of("SEQ_INQUIRY_MNG_ID", "SEQ_USER_ID", "S3_KEY", "INQUIRY_STATUS", "INQUIRY_TYPE",
                        "TITLE", "DELETE_FLAG", "REG_DATE", "UPDATE_DATE", "RESPONDER_LOGIN_ID"),
                List.of(10L, 20L, "fixture/key", "01", "02", "テスト件名", false,
                        created, created.plusMinutes(5), 30L));
    }

    /** 管理者サイトユーザ権限詳細マスタID、管理者サイトユーザ権限管理マスタID、管理者サイト権限マスタIDがそれぞれの列に渡ることを検証する。 */
    @Test
    void bindsRoleDetailInInsertColumnOrder() {
        var detail = new RootUserRoleDetailMt();
        var created = LocalDateTime.of(2026, 1, 1, 0, 0);
        detail.setSeqRootUserRoleDetailMtId(11L);
        detail.setSeqRootUserRoleMngMtId(22L);
        detail.setSeqRootRoleMtId(33L);
        detail.setRegDate(created);
        detail.setUpdateDate(created.plusDays(1));

        assertInsert(RootUserRoleDetailMtMapper.class, detail,
                List.of("SEQ_ROOT_USER_ROLE_DETAIL_MT_ID", "SEQ_ROOT_USER_ROLE_MNG_MT_ID",
                        "SEQ_ROOT_ROLE_MT_ID", "REG_DATE", "UPDATE_DATE"),
                List.of(11L, 22L, 33L, created, created.plusDays(1)));
    }

    /**
     * 単表の検索結果と、目標体重・ファイル設定を結合する利用者詳細を列挙する。
     *
     * @return Mapper、検索SQLのID、結果オブジェクトの組
     */
    private static Stream<Arguments> selectedRows() {
        return Stream.of(
                arguments(ApiLogMapper.class, "findActive", new ApiLog()),
                arguments(BmiRangeMtMapper.class, "findActive", new BmiRangeMt()),
                arguments(HealthInfoMapper.class, "findActiveByIdAndUser", new HealthInfo()),
                arguments(HealthInfoFileSettingMapper.class, "selectByPrimaryKey", new HealthInfoFileSetting()),
                arguments(InquiryStatusMtMapper.class, "findActive", new InquiryStatusMt()),
                arguments(InquiryTypeMtMapper.class, "findActive", new InquiryTypeMt()),
                arguments(NewsInfoMapper.class, "findActiveById", new NewsInfo()),
                arguments(RootLoginInfoMapper.class, "findActiveById", new RootLoginInfo()),
                arguments(RootRoleMtMapper.class, "findActive", new RootRoleMt()),
                arguments(RootUserNoteInfoMapper.class, "findActiveById", new RootUserNoteInfo()),
                arguments(DashboardUserInfoMapper.class, "findActiveById", new DashboardUserInfo()),
                arguments(DashboardUserInfoMapper.class, "findActiveDetail", new CompositeUser()),
                arguments(UserHealthGoalMapper.class, "findActiveBySeqUserId", new UserHealthGoal()),
                arguments(UserRecoveryTokenMapper.class, "findActiveByUserAndToken", new UserRecoveryToken()));
    }

    /**
     * 同じ型の識別子や日時を区別できるよう列ごとに値を変える。
     *
     * @param type
     *     XMLで宣言されたJDBC型
     * @param position
     *     1から始まる列番号
     * @return 列の型に対応するテスト値
     */
    private static Object columnValue(JdbcType type, int position) {
        return switch (type) {
        case BIGINT -> 3_000_000_000L + position;
        case INTEGER -> position;
        case BIT -> position % 2 == 0;
        case VARCHAR -> "column-" + position;
        case DECIMAL -> BigDecimal.valueOf(position, 2);
        case DATE -> LocalDate.of(2026, 1, 1).plusDays(position);
        case TIMESTAMP -> LocalDateTime.of(2026, 1, 1, 0, 0).plusSeconds(position);
        default -> fail("未対応のJDBC型: " + type);
        };
    }

    /**
     * 登録SQLの列順と、その順序でバインドされる値を照合する。
     *
     * @param mapper
     *     登録先のMapper
     * @param row
     *     登録する行
     * @param columns
     *     登録先の列
     * @param values
     *     各列に対応する値
     */
    private void assertInsert(Class<?> mapper, Object row, List<String> columns, List<?> values) {
        var configuration = new Configuration();
        configuration.addMapper(mapper);
        var insert = configuration.getMappedStatement(mapper.getName() + ".insert");
        var bean = SystemMetaObject.forObject(row);
        var bound = insert.getBoundSql(row);
        String sql = bound.getSql().replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
        assertTrue(sql.contains("(" + String.join(",", columns) + ")VALUES("), sql);
        assertEquals(values, bound.getParameterMappings().stream()
                .map(binding -> bean.getValue(binding.getProperty())).toList());
    }
}
