package jp.co.ha.db.mapper.custom;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.apache.ibatis.builder.BuilderException;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.domain.PageRequest;

import jp.co.ha.db.entity.HealthInfoExample;
import jp.co.ha.db.entity.InquiryManagementExample;
import jp.co.ha.db.entity.UserExample;
import jp.co.ha.db.entity.custom.CompositeHealthInfoKey;
import jp.co.ha.db.mapper.ApiLogMapper;
import jp.co.ha.db.mapper.UserMapper;

/**
 * 結合・集計・バッチ抽出のSQLに有効条件が適用されることを確認する。
 *
 * @version 1.0.0
 */
public class ActiveRecordMapperSqlTest {

    /** Readerの不正な範囲や整数の乗算で折り返した開始位置をSQL実行前に拒否する。 */
    @Test
    void rejectsInvalidBatchPages() {
        for (var invalid : List.of(Map.of("_skiprows", -1, "_pagesize", 10),
                Map.of("_skiprows", 0, "_pagesize", 0),
                Map.of("_page", 1073741824, "_skiprows", 0, "_pagesize", 4))) {
            assertThrows(BuilderException.class, () -> sql(CompositeUserMapper.class, "selectAnalysisTarget", invalid));
        }
        var batch = sql(CompositeUserMapper.class, "selectAnalysisTarget",
                Map.of("_page", 1, "_skiprows", 5, "_pagesize", 5));
        assertTrue(normalized(batch).endsWith("ORDER BY U.SEQ_USER_ID ASC, HG.SEQ_HEALTH_GOAL_ID ASC LIMIT ?, ?"));
        assertEquals(List.of("_skiprows", "_pagesize"), parameters(batch));
    }

    /** ユーザ一覧の条件省略時にも削除済みユーザを除外し、並び順とページを独立に指定できる。 */
    @Test
    void appliesUserOrderingAndPagingIndependently() {
        var example = new UserExample();
        String base = normalized(sql(CompositeUserMapper.class, "selectAll", null));
        assertTrue(base.endsWith("WHERE U.DELETE_FLAG = FALSE"), base);
        assertEquals(base, normalized(sql(CompositeUserMapper.class, "selectAll", example)));
        example.setPageable(PageRequest.of(2, 5));
        var page = sql(CompositeUserMapper.class, "selectAll", example);
        assertEquals(base + " ORDER BY U.SEQ_USER_ID ASC LIMIT ?, ?", normalized(page));
        assertEquals(List.of("pageable.offset", "pageable.pageSize"), parameters(page));
        example.setPageable(null);
        example.setOrderByClause("U.SEQ_USER_ID DESC");
        assertEquals(base + " ORDER BY U.SEQ_USER_ID DESC",
                normalized(sql(CompositeUserMapper.class, "selectAll", example)));
        example.setOrderByClause("SEQ_USER_ID DESC");
        assertEquals(base + " ORDER BY U.SEQ_USER_ID DESC",
                normalized(sql(CompositeUserMapper.class, "selectAll", example)));
        example.setOrderByClause("HF.SEQ_USER_ID DESC");
        assertThrows(BuilderException.class, () -> sql(CompositeUserMapper.class, "selectAll", example));
    }

    /** 回復対象のアカウント検索では更新用の検索にだけ行ロックを付ける。 */
    @Test
    void locksOnlyWhenUpdatingAnActiveAccount() {
        var read = sql(AccountRecoveryMapper.class, "findActiveAccount", 1L);
        var locked = sql(AccountRecoveryMapper.class, "lockActiveAccount", 1L);
        assertTrue(normalized(read).endsWith("WHERE DELETE_FLAG = FALSE AND SEQ_USER_ID = ?"));
        assertEquals(normalized(read) + " FOR UPDATE", normalized(locked));
        assertEquals(List.of("userId"), parameters(locked));
    }

    /**
     * ユーザ登録の月次グラフで、件数集計と期間内の登録日取得の両方から削除済みユーザを除外することを検証する。
     */
    @Test
    void userGraphFiltersTheCountAndTheOuterDates() {
        LocalDateTime from = LocalDateTime.of(2026, 1, 1, 0, 0);
        BoundSql boundSql = sql(UserMapper.class, "selectUserByRegDate",
                Map.of("from", from, "to", from.plusMonths(1)));
        String sql = normalized(boundSql);

        assertAll(
                () -> assertTrue(sql.contains("FROM USER WHERE DELETE_FLAG = FALSE GROUP BY"), sql),
                () -> assertTrue(sql.contains("WHERE U.REG_DATE BETWEEN ? AND ? AND U.DELETE_FLAG = FALSE AND"), sql),
                () -> assertEquals(List.of("from", "to"), parameters(boundSql)));
    }

    /**
     * 指定した管理者の詳細を検索するSQLで、削除済みのログイン情報と権限を除外し、権限ID順で取得することを検証する。
     */
    @Test
    void administratorDetailsRequireBothAnActiveUserAndActiveRoles() {
        BoundSql boundSql = sql(CompositeRootUserInfoMapper.class,
                "selectBySeqRootLoginInfoId", 42L);
        String sql = normalized(boundSql);

        assertAll(
                () -> assertTrue(sql.contains("LI.SEQ_ROOT_LOGIN_INFO_ID = ?"), sql),
                () -> assertTrue(sql.contains("AND LI.DELETE_FLAG = FALSE AND RM.DELETE_FLAG = FALSE"), sql),
                () -> assertTrue(sql.endsWith("ORDER BY RM.SEQ_ROOT_ROLE_MT_ID"), sql),
                () -> assertEquals(List.of("seqRootLoginInfoId"), parameters(boundSql)));
    }

    /**
     * 問い合わせ一覧で論理削除条件が問い合わせ本体と結合先マスタに適用され、指定時だけページ制限が付くことを検証する。
     *
     * @param paged
     *     並び順とページングを指定する場合は {@code true}
     */
    @ParameterizedTest
    @ValueSource(booleans = { false, true })
    void inquiryListFiltersTheMainRowAndBothMastersBeforePaging(boolean paged) {
        InquiryManagementExample example = new InquiryManagementExample();
        if (paged) {
            example.setOrderByClause("IM.SEQ_INQUIRY_MNG_ID DESC");
            example.setPageable(PageRequest.of(2, 10));
        }
        BoundSql boundSql = sql(CompositeInquriyMapper.class, "selectAll", example);
        String sql = normalized(boundSql);

        assertAll(
                () -> assertTrue(sql.contains("AND SM.DELETE_FLAG = FALSE)"), sql),
                () -> assertTrue(sql.contains("AND TM.DELETE_FLAG = FALSE)"), sql),
                () -> assertTrue(sql.contains("WHERE IM.DELETE_FLAG = FALSE"), sql),
                () -> assertEquals(paged,
                        sql.endsWith("ORDER BY IM.SEQ_INQUIRY_MNG_ID DESC LIMIT ?, ?")),
                () -> assertEquals(paged ? List.of("pageable.offset", "pageable.pageSize") : List.of(),
                        parameters(boundSql)));
    }

    /**
     * 日次抽出用SQLで対象期間の有効なAPI通信ログを登録日時順にページ取得することを検証する。
     */
    @Test
    void dailyApiLogExtractionFiltersActiveRowsWithinItsPeriodBeforePaging() {
        LocalDateTime from = LocalDateTime.of(2026, 1, 1, 0, 0);
        BoundSql boundSql = sql(ApiLogMapper.class, "selectByRegDate",
                Map.of("from", from, "to", from.plusDays(1), "_skiprows", 50, "_pagesize", 25));
        String sql = normalized(boundSql);

        assertAll(
                () -> assertTrue(sql.endsWith("WHERE REG_DATE BETWEEN ? AND ? AND DELETE_FLAG = FALSE ORDER BY REG_DATE ASC, SEQ_API_LOG_ID ASC LIMIT ?, ?"), sql),
                () -> assertEquals(List.of("from", "to", "_skiprows", "_pagesize"), parameters(boundSql)));
    }

    /**
     * 削除済みBMIマスタを外部結合の条件で除外し、その範囲を参照する健康情報が取得対象に残ることを検証する。
     *
     * @param list
     *     一覧取得を確認する場合は {@code true}、主キー検索を確認する場合は {@code false}
     */
    @ParameterizedTest
    @ValueSource(booleans = { false, true })
    void inactiveBmiMasterIsExcludedInTheJoinWithoutDroppingTheHealthRecord(boolean list) {
        Object parameter;
        if (list) {
            parameter = new HealthInfoExample();
        } else {
            CompositeHealthInfoKey key = new CompositeHealthInfoKey();
            key.setSeqHealthInfoId(100L);
            key.setSeqUserId(42L);
            parameter = key;
        }
        String sql = normalized(sql(CompositeHealthInfoMapper.class,
                list ? "selectAll" : "selectByPrimaryKey", parameter));
        String where = sql.substring(sql.indexOf(" WHERE "));

        assertAll(
                () -> assertTrue(sql.contains("LEFT OUTER JOIN BMI_RANGE_MT BRM ON HI.SEQ_BMI_RANGE_MT_ID = BRM.SEQ_BMI_RANGE_MT_ID AND BRM.DELETE_FLAG = FALSE"), sql),
                () -> assertTrue(where.contains("HI.DELETE_FLAG = FALSE"), sql),
                () -> assertFalse(where.contains("BRM.DELETE_FLAG"), sql));
    }

    /**
     * 指定したマッパーの動的SQLを評価して検証用の情報を取り出す。
     *
     * @param mapper
     *     SQLを定義しているMyBatisマッパー型
     * @param statement
     *     マッパー内のステートメント名
     * @param parameter
     *     動的SQLの評価に渡すパラメーター
     * @return 対象パラメーターを適用したSQLとバインド情報
     */
    private BoundSql sql(Class<?> mapper, String statement, Object parameter) {
        Configuration configuration = new Configuration();
        configuration.addMapper(mapper);
        return configuration.getMappedStatement(mapper.getName() + "." + statement)
                .getBoundSql(parameter);
    }

    /**
     * SQLの空白と大小文字を統一し、句を比較できる形にする。
     *
     * @param boundSql
     *     パラメーター適用後のSQL
     * @return 空白を一つにまとめて大文字に変換したSQL
     */
    private String normalized(BoundSql boundSql) {
        return boundSql.getSql().replaceAll("\\s+", " ").trim().toUpperCase(Locale.ROOT);
    }

    /**
     * プレースホルダーと引数の対応を検証するためにパラメーター名を抽出する。
     *
     * @param boundSql
     *     パラメーター適用後のSQL
     * @return プレースホルダーの出現順に並べたパラメーター名
     */
    private List<String> parameters(BoundSql boundSql) {
        return boundSql.getParameterMappings().stream().map(ParameterMapping::getProperty).toList();
    }
}
