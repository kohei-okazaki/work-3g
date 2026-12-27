package jp.co.ha.db.mapper;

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

import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.db.SelectOption.SortType;
import jp.co.ha.db.condition.CompositeHealthInfoKey;
import jp.co.ha.db.condition.SortColumns;

/**
 * 結合・集計・バッチ抽出のSQLに有効条件が適用されることを確認する。
 *
 * @version 1.0.0
 */
public class ActiveRecordMapperSqlTest {

    /** 旧方式の回復トークン検索でも、未削除・所有者・発行日時の下限を維持する。 */
    @Test
    void restrictsLegacyRecoveryTokensByOwnerAndIssueTime() {
        var args = Map.of("seqUserId", 42L, "token", "test-token",
                "issuedAfter", LocalDateTime.of(2030, 1, 2, 11, 0));
        var bound = sql(UserRecoveryTokenMapper.class, "findActiveByUserAndToken", args);
        assertEquals(List.of("seqUserId", "token", "issuedAfter"), parameters(bound));
        assertTrue(normalized(bound).contains(
                "WHERE DELETE_FLAG = FALSE AND SEQ_USER_ID = ? AND TOKEN = ? AND TOKEN_CREATE_DATE > ?"));
    }

    /** 現行の回復トークンはDBのUTC時刻を基準に1時間後を有効期限とする。 */
    @Test
    void expiresRecoveryTokensOneHourAfterIssue() {
        var bound = sql(UserRecoveryTokenMapper.class, "insertToken", Map.of(
                "seqUserId", 42L, "digest", new byte[32], "issuedAt", LocalDateTime.of(2030, 1, 2, 12, 0),
                "version", 2L, "addressFingerprint", "fingerprint"));
        assertEquals(List.of("seqUserId", "digest", "issuedAt", "version", "addressFingerprint"), parameters(bound));
        assertTrue(normalized(bound).contains("VALUES ( ?, ?, ?, TIMESTAMPADD(HOUR, 1, UTC_TIMESTAMP(6)),"));
    }

    /** 期間を広げても所有者・未削除条件が両範囲に適用され、同日同時刻はID順になる。 */
    @Test
    void scopesDailyMeasurementsAndGoalToOwner() {
        var start = LocalDateTime.of(2024, 2, 29, 0, 0).toLocalDate();
        var args = Map.of("seqUserId", 42L, "start", start, "end", start.plusDays(1),
                "comparisonStart", start.minusMonths(1), "comparisonEnd", start);
        var bound = sql(HealthInfoMapper.class, "findDailyMeasurements", args);
        assertSame(args, bound.getParameterObject());
        assertEquals(List.of("seqUserId", "start", "end", "comparisonStart", "comparisonEnd"), parameters(bound));
        String query = normalized(bound);
        assertTrue(query.contains("WHERE SEQ_USER_ID = ? AND DELETE_FLAG = FALSE AND ("));
        assertTrue(query.contains("ORDER BY HEALTH_INFO_REG_DATE DESC, SEQ_HEALTH_INFO_ID DESC"));
        assertTrue(query.contains("HEALTH_INFO_REG_DATE >= ? AND HEALTH_INFO_REG_DATE < ?"));
        var insert = sql(UserHealthGoalMapper.class, "insert", new jp.co.ha.db.entity.UserHealthGoal());
        assertEquals(List.of("seqHealthGoalId", "seqUserId", "weight", "baselineWeight",
                "bodyFatPercentage", "muscleMass", "waistCircumference",
                "baselineBodyFatPercentage", "baselineMuscleMass", "baselineWaistCircumference",
                "deleteFlag", "regDate", "updateDate"), parameters(insert));
        var latest = sql(HealthInfoMapper.class, "findActiveBySeqUserId",
                Map.of("seqUserId", 1L, "option", new jp.co.ha.common.db.SelectOption.SelectOptionBuilder()
                        .limit(1).build()));
        assertTrue(normalized(latest).contains("WHERE DELETE_FLAG = FALSE AND SEQ_USER_ID = ?"));
    }

    /** Readerの不正な範囲や整数の乗算で折り返した開始位置をSQL実行前に拒否する。 */
    @Test
    void rejectsInvalidBatchPages() {
        for (var invalid : List.of(Map.of("_pagesize", 10), Map.of("_skiprows", 0),
                Map.of("_page", "0", "_skiprows", 0, "_pagesize", 10),
                Map.of("_skiprows", -1, "_pagesize", 10),
                Map.of("_skiprows", 0, "_pagesize", 0),
                Map.of("_page", 1073741824, "_skiprows", 0, "_pagesize", 4))) {
            assertThrows(BuilderException.class,
                    () -> sql(DashboardUserInfoMapper.class, "selectAnalysisTarget", invalid));
        }
        var batch = sql(DashboardUserInfoMapper.class, "selectAnalysisTarget",
                Map.of("_page", 1, "_skiprows", 5, "_pagesize", 5));
        assertTrue(normalized(batch).endsWith("ORDER BY U.SEQ_USER_ID ASC, HG.SEQ_HEALTH_GOAL_ID ASC LIMIT ?, ?"));
        assertEquals(List.of("_skiprows", "_pagesize"), parameters(batch));
    }

    /** 結合検索の同順位を最後の指定方向と同じ主キー順で確定し、指定済みの主キーは重複させない。 */
    @Test
    void stabilizesJoinedPagesWithTheLastSortDirection() {
        var columns = SortColumns.HEALTH_INFO;
        String order = "weight asc, hi.reg_date desc";
        assertEquals("HI.SEQ_HEALTH_INFO_ID ASC", columns.joinedOrderBy(null, true));
        assertEquals("HI.WEIGHT ASC, HI.REG_DATE DESC", columns.joinedOrderBy(order, false));
        assertEquals("HI.WEIGHT ASC, HI.REG_DATE DESC, HI.SEQ_HEALTH_INFO_ID DESC",
                columns.joinedOrderBy(order, true));
        assertEquals("HI.SEQ_HEALTH_INFO_ID ASC, HI.WEIGHT DESC",
                columns.joinedOrderBy("SEQ_HEALTH_INFO_ID ASC, WEIGHT DESC", true));
        assertThrows(IllegalArgumentException.class, () -> columns.joinedOrderBy("WEIGHT SIDEWAYS", true));
        assertThrows(IllegalStateException.class, () -> SortColumns.API_LOG.joinedOrderBy("REG_DATE ASC", true));
    }

    /** ユーザ一覧の条件省略時にも削除済みユーザを除外し、並び順とページを独立に指定できる。 */
    @Test
    void appliesUserOrderingAndPagingIndependently() {
        var builder = new SelectOptionBuilder();
        String base = normalized(sql(DashboardUserInfoMapper.class, "findActiveDetails", null));
        assertTrue(base.endsWith("WHERE U.DELETE_FLAG = FALSE"), base);
        assertEquals(base, normalized(sql(DashboardUserInfoMapper.class, "findActiveDetails",
                Map.of("option", builder.build()))));
        var page = sql(DashboardUserInfoMapper.class, "findActiveDetails",
                Map.of("option", builder.pageable(PageRequest.of(2, 5)).build()));
        assertEquals(base + " ORDER BY U.SEQ_USER_ID ASC LIMIT ?, ?", normalized(page));
        assertEquals(List.of("option.pageable.offset", "option.pageable.pageSize"), parameters(page));
        for (String column : List.of("U.SEQ_USER_ID", "SEQ_USER_ID")) {
            var option = new SelectOptionBuilder().orderBy(column, SortType.DESC).build();
            assertEquals(base + " ORDER BY U.SEQ_USER_ID DESC",
                    normalized(sql(DashboardUserInfoMapper.class, "findActiveDetails", Map.of("option", option))));
        }
        var invalid = new SelectOptionBuilder().orderBy("HF.SEQ_USER_ID", SortType.DESC).build();
        assertThrows(BuilderException.class,
                () -> sql(DashboardUserInfoMapper.class, "findActiveDetails", Map.of("option", invalid)));
    }

    /** 回復対象の一般利用者検索では更新用の検索にだけ行ロックを付ける。 */
    @Test
    void locksOnlyWhenUpdatingAnActiveDashboardUser() {
        var read = sql(DashboardUserInfoMapper.class, "findActiveDashboardUser", 1L);
        var locked = sql(DashboardUserInfoMapper.class, "lockActiveDashboardUser", 1L);
        assertTrue(normalized(read).endsWith("WHERE DELETE_FLAG = FALSE AND SEQ_USER_ID = ?"));
        assertEquals(normalized(read) + " FOR UPDATE", normalized(locked));
        assertEquals(List.of("seqUserId"), parameters(locked));
    }

    /**
     * 一般利用者の月次グラフが集計前に対象期間と有効行を絞り、日付順で返すことを検証する。
     */
    @Test
    void userGraphCountsActiveRegistrationsWithinMonth() {
        LocalDateTime from = LocalDateTime.of(2026, 1, 1, 0, 0);
        BoundSql boundSql = sql(DashboardUserInfoMapper.class, "selectUserByRegDate",
                Map.of("from", from, "to", from.plusMonths(1)));
        String sql = normalized(boundSql);

        assertAll(
                () -> assertTrue(sql.startsWith("SELECT COUNT(*) AS COUNT, DATE(REG_DATE) AS DATE FROM DASHBOARD_USER_INFO"), sql),
                () -> assertTrue(sql.endsWith("WHERE DELETE_FLAG = FALSE AND REG_DATE BETWEEN ? AND ? "
                        + "GROUP BY DATE(REG_DATE) ORDER BY DATE(REG_DATE)"), sql),
                () -> assertEquals(List.of("from", "to"), parameters(boundSql)));
    }

    /**
     * 指定した管理者の詳細を検索するSQLで、削除済みのログイン情報と権限を除外し、管理者サイト権限マスタID順で取得することを検証する。
     */
    @Test
    void administratorDetailsRequireBothAnActiveUserAndActiveRoles() {
        BoundSql boundSql = sql(RootLoginInfoMapper.class,
                "findActiveWithRoles", 42L);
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
        var builder = new SelectOptionBuilder();
        if (paged) {
            builder.orderBy("IM.SEQ_INQUIRY_MNG_ID", SortType.DESC).pageable(PageRequest.of(2, 10));
        }
        BoundSql boundSql = sql(InquiryManagementMapper.class, "findActiveDetails", Map.of("option", builder.build()));
        String sql = normalized(boundSql);

        assertAll(
                () -> assertTrue(sql.contains("AND SM.DELETE_FLAG = FALSE )"), sql),
                () -> assertTrue(sql.contains("AND TM.DELETE_FLAG = FALSE )"), sql),
                () -> assertTrue(sql.contains("WHERE IM.DELETE_FLAG = FALSE"), sql),
                () -> assertEquals(paged,
                        sql.endsWith("ORDER BY IM.SEQ_INQUIRY_MNG_ID DESC LIMIT ?, ?")),
                () -> assertEquals(paged ? List.of("option.pageable.offset", "option.pageable.pageSize") : List.of(),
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
            parameter = Map.of("option", new SelectOptionBuilder().build());
        } else {
            var key = new CompositeHealthInfoKey(100L, 42L);
            parameter = key;
        }
        String sql = normalized(sql(HealthInfoMapper.class,
                list ? "findActiveDetails" : "findActiveDetail", parameter));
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
