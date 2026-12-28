package jp.co.ha.db.mapper;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;

import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.db.SelectOption.SortType;
import jp.co.ha.db.condition.CompositeHealthInfoKey;
import jp.co.ha.db.condition.HealthInfoCountCondition;
import jp.co.ha.db.condition.HealthInfoPeriodCondition;

/**
 * 検索SQLが削除済み健康情報を除外し、所有者・期間・ページング条件を維持することを確認する。
 *
 * @version 1.0.0
 */
public class HealthInfoActiveSqlTest {

    /** 管理画面の総件数と、ユーザIDと健康情報IDを単独または両方指定した件数の絞り込みを区別する。 */
    @Test
    void appliesOnlySpecifiedCountFilters() {
        String base = "SELECT COUNT(*) FROM HEALTH_INFO WHERE DELETE_FLAG = FALSE";
        var all = boundSql(HealthInfoMapper.class, "countActive", new HealthInfoCountCondition(null, null));
        var byId = boundSql(HealthInfoMapper.class, "countActive", new HealthInfoCountCondition(17L, null));
        var byUser = boundSql(HealthInfoMapper.class, "countActive", new HealthInfoCountCondition(null, 4L));
        var both = boundSql(HealthInfoMapper.class, "countActive", new HealthInfoCountCondition(17L, 4L));

        assertEquals(base, normalizedSql(all));
        assertTrue(parameters(all).isEmpty());
        assertEquals(base + " AND SEQ_HEALTH_INFO_ID = ?", normalizedSql(byId));
        assertEquals(List.of("seqHealthInfoId"), parameters(byId));
        assertEquals(base + " AND SEQ_USER_ID = ?", normalizedSql(byUser));
        assertEquals(List.of("seqUserId"), parameters(byUser));
        assertEquals(base + " AND SEQ_HEALTH_INFO_ID = ? AND SEQ_USER_ID = ?", normalizedSql(both));
        assertEquals(List.of("seqHealthInfoId", "seqUserId"), parameters(both));
    }

    /** 利用者を省略できる期間一覧と、利用者条件を常に必要とする期間件数の違いを検証する。 */
    @Test
    void retainsOwnerFilterForPeriodCountEvenWithoutSeqUserId() {
        var time = LocalDateTime.of(2026, 1, 1, 0, 0);
        var period = new HealthInfoPeriodCondition(null, time, time);
        var all = boundSql(HealthInfoMapper.class, "findActiveInPeriod", Map.of("period", period));
        var count = boundSql(HealthInfoMapper.class, "countActiveInPeriod", period);
        var owned = boundSql(HealthInfoMapper.class, "findActiveInPeriod",
                Map.of("period", new HealthInfoPeriodCondition(4L, time, time.plusDays(1))));

        String range = " AND HEALTH_INFO_REG_DATE BETWEEN ? AND ?";
        String owner = "WHERE DELETE_FLAG = FALSE AND SEQ_USER_ID = ?";
        assertTrue(normalizedSql(all).endsWith("WHERE DELETE_FLAG = FALSE" + range));
        assertEquals(List.of("period.from", "period.to"), parameters(all));
        assertTrue(normalizedSql(count).endsWith(owner + range));
        assertEquals(List.of("seqUserId", "from", "to"), parameters(count));
        assertTrue(normalizedSql(owned).endsWith(owner + range));
        assertEquals(List.of("period.seqUserId", "period.from", "period.to"), parameters(owned));
    }

    /**
     * 健康情報の詳細検索で、ユーザIDと健康情報IDの一致および有効なレコードであることが条件になることを検証する。
     */
    @Test
    void detailSearchRequiresAnActiveRecordAndBothIds() {
        var key = new CompositeHealthInfoKey(100L, 42L);

        BoundSql boundSql = boundSql(HealthInfoMapper.class,
                "findActiveDetail", key);
        String sql = normalizedSql(boundSql);
        assertAll(
                () -> assertTrue(sql.contains("LEFT OUTER JOIN BMI_RANGE_MT"), sql),
                () -> assertTrue(sql.endsWith("WHERE HI.SEQ_USER_ID = ? AND HI.SEQ_HEALTH_INFO_ID = ? AND HI.DELETE_FLAG = FALSE"), sql),
                () -> assertEquals(List.of("seqUserId", "seqHealthInfoId"), parameters(boundSql)));
    }

    /**
     * 管理者向けの健康情報一覧で、削除済みレコードを除外した後に健康情報IDの降順でページ取得することを検証する。
     */
    @Test
    void administratorListFiltersActiveRecordsBeforePaging() {
        var option = new SelectOptionBuilder().orderBy("HI.SEQ_HEALTH_INFO_ID", SortType.DESC)
                .pageable(PageRequest.of(2, 10)).build();
        BoundSql boundSql = boundSql(HealthInfoMapper.class, "findActiveDetails", Map.of("option", option));
        String sql = normalizedSql(boundSql);
        assertAll(
                () -> assertTrue(sql.endsWith("WHERE HI.DELETE_FLAG = FALSE ORDER BY HI.SEQ_HEALTH_INFO_ID DESC LIMIT ?, ?"), sql),
                () -> assertEquals(List.of("option.pageable.offset", "option.pageable.pageSize"), parameters(boundSql)));
    }

    /**
     * ページング未指定の管理者向け健康情報一覧でも、削除済みレコードが除外されることを検証する。
     */
    @Test
    void administratorListWithoutPagingAlsoExcludesDeletedRecords() {
        BoundSql boundSql = boundSql(HealthInfoMapper.class, "findActiveDetails",
                Map.of("option", new SelectOptionBuilder().build()));

        assertTrue(normalizedSql(boundSql).endsWith("WHERE HI.DELETE_FLAG = FALSE"));
    }

    /**
     * 健康情報の月次グラフが集計前に作成日時の期間と有効行を絞り、日付順で返すことを検証する。
     */
    @Test
    void monthlyGraphCountsActiveHealthInfoWithinMonth() {
        LocalDateTime from = LocalDateTime.of(2026, 1, 1, 0, 0);
        BoundSql boundSql = boundSql(HealthInfoMapper.class,
                "selectDailyHealthInfoCounts", Map.of("from", from, "to", from.plusMonths(1)));
        String sql = normalizedSql(boundSql);
        assertAll(
                () -> assertTrue(sql.startsWith("SELECT COUNT(*) AS COUNT, DATE(HEALTH_INFO_REG_DATE) AS DATE FROM HEALTH_INFO"), sql),
                () -> assertTrue(sql.endsWith("WHERE DELETE_FLAG = FALSE AND HEALTH_INFO_REG_DATE BETWEEN ? AND ? "
                        + "GROUP BY DATE(HEALTH_INFO_REG_DATE) ORDER BY DATE(HEALTH_INFO_REG_DATE)"), sql),
                () -> assertEquals(List.of("from", "to"), parameters(boundSql)));
    }

    /**
     * バッチ抽出用SQLで、指定期間の有効な健康情報を健康情報IDの昇順でページ取得することを検証する。
     */
    @Test
    void batchReaderFiltersActiveRecordsWithinThePeriodBeforePaging() {
        LocalDateTime from = LocalDateTime.of(2026, 1, 1, 0, 0);
        BoundSql boundSql = boundSql(HealthInfoMapper.class,
                "selectByHealthInfoRegDate", Map.of("from", from, "to", from.plusDays(1),
                        "_skiprows", 100, "_pagesize", 50));
        String sql = normalizedSql(boundSql);
        assertAll(
                () -> assertTrue(sql.endsWith("WHERE HEALTH_INFO_REG_DATE BETWEEN ? AND ? AND DELETE_FLAG = FALSE ORDER BY SEQ_HEALTH_INFO_ID ASC LIMIT ?, ?"), sql),
                () -> assertEquals(List.of("from", "to", "_skiprows", "_pagesize"), parameters(boundSql)));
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
    private BoundSql boundSql(Class<?> mapper, String statement, Object parameter) {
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
    private String normalizedSql(BoundSql boundSql) {
        return boundSql.getSql().replaceAll("\\s+", " ").trim()
                .toUpperCase(Locale.ROOT);
    }

    /**
     * プレースホルダーと引数の対応を検証するためにパラメーター名を抽出する。
     *
     * @param boundSql
     *     パラメーター適用後のSQL
     * @return プレースホルダーの出現順に並べたパラメーター名
     */
    private List<String> parameters(BoundSql boundSql) {
        return boundSql.getParameterMappings().stream()
                .map(ParameterMapping::getProperty).toList();
    }

}
