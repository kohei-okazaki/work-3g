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

import jp.co.ha.db.entity.custom.CompositeHealthInfoKey;

import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;

import jp.co.ha.common.db.SelectOption.SortType;

/**
 * 検索SQLが削除済み健康情報を除外し、所有者・期間・ページング条件を維持することを確認する。
 *
 * @version 1.0.0
 */
public class HealthInfoActiveSqlTest {

    /**
     * 健康情報の詳細検索で、ユーザIDと健康情報IDの一致および有効なレコードであることが条件になることを検証する。
     */
    @Test
    void detailSearchRequiresAnActiveRecordAndBothIds() {
        CompositeHealthInfoKey key = new CompositeHealthInfoKey();
        key.setSeqUserId(42L);
        key.setSeqHealthInfoId(100L);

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
     * 健康情報の月次グラフで、件数集計と期間内の登録日取得の両方から削除済みレコードを除外することを検証する。
     */
    @Test
    void monthlyGraphFiltersBothTheCountAndTheOuterDateSelection() {
        LocalDateTime from = LocalDateTime.of(2026, 1, 1, 0, 0);
        BoundSql boundSql = boundSql(HealthInfoMapper.class,
                "selectDailyHealthInfoCounts", Map.of("from", from, "to", from.plusMonths(1)));
        String sql = normalizedSql(boundSql);
        assertAll(
                () -> assertTrue(sql.contains("FROM HEALTH_INFO WHERE DELETE_FLAG = FALSE GROUP BY"), sql),
                () -> assertTrue(sql.contains("WHERE HI.HEALTH_INFO_REG_DATE BETWEEN ? AND ? AND HI.DELETE_FLAG = FALSE AND"), sql),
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
