package jp.co.ha.business.db.crud.read.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageRequest;

import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.db.SelectOption.SortType;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.HealthInfoExample;
import jp.co.ha.db.entity.custom.CompositeHealthInfo;
import jp.co.ha.db.entity.custom.CompositeHealthInfoKey;
import jp.co.ha.db.entity.custom.CompositeMonthlyRegData;
import jp.co.ha.db.mapper.HealthInfoMapper;
import jp.co.ha.db.mapper.custom.CompositeHealthInfoMapper;

/**
 * 健康情報の検索・件数取得が有効な情報に限定されることを、生成SQLとバインド値で確認する。
 *
 * @version 1.0.0
 */
public class HealthInfoSearchServiceImplTest {

    /** サービスから渡された検索・件数取得条件を捕捉するモック。 */
    private HealthInfoMapper mapper;
    /** 利用者と健康情報の結合検索を検証するモック。 */
    private CompositeHealthInfoMapper detailMapper;
    /** 有効な健康情報に絞り込む検索サービスの検証対象。 */
    private HealthInfoSearchServiceImpl service;

    /**
     * 各テストで検索条件を捕捉できるようにMapperのモックを注入する。
     */
    @BeforeEach
    void setUp() {
        mapper = mock(HealthInfoMapper.class);
        detailMapper = mock(CompositeHealthInfoMapper.class);
        service = new HealthInfoSearchServiceImpl(mapper, detailMapper);
    }

    /**
     * 健康情報の詳細取得では利用者IDも検索キーに含める。
     */
    @Test
    void restrictsHealthInfoDetailToItsOwner() {
        var detail = new CompositeHealthInfo();
        when(detailMapper.selectByPrimaryKey(any(CompositeHealthInfoKey.class)))
                .thenReturn(detail);

        assertSame(detail, service.findHealthInfoDetail(100L, 42L));

        var key = ArgumentCaptor.forClass(CompositeHealthInfoKey.class);
        verify(detailMapper).selectByPrimaryKey(key.capture());
        assertEquals(100L, key.getValue().getSeqHealthInfoId());
        assertEquals(42L, key.getValue().getSeqUserId());
    }

    /**
     * 健康情報の詳細一覧では指定ページと登録日時の降順を維持する。
     */
    @Test
    void pagesHealthInfoDetailsByRegistrationDate() {
        var options = new SelectOptionBuilder()
                .orderBy("HEALTH_INFO_REG_DATE", SortType.DESC)
                .pageable(PageRequest.of(2, 10)).build();
        var details = List.of(new CompositeHealthInfo());
        when(detailMapper.selectAll(any(HealthInfoExample.class))).thenReturn(details);

        assertEquals(details, service.findHealthInfoDetailList(options));

        var example = ArgumentCaptor.forClass(HealthInfoExample.class);
        verify(detailMapper).selectAll(example.capture());
        assertEquals("HEALTH_INFO_REG_DATE DESC", example.getValue().getOrderByClause());
        assertEquals(options.getPageable(), example.getValue().getPageable());
    }

    /**
     * 前回の健康情報がある場合は降順の先頭を返す。
     */
    @Test
    void returnsMostRecentPreviousHealthInfo() {
        var previous = new HealthInfo();
        previous.setSeqHealthInfoId(99L);
        when(mapper.selectByExample(any(HealthInfoExample.class)))
                .thenReturn(List.of(previous, new HealthInfo()));
        var options = new SelectOptionBuilder()
                .orderBy("SEQ_HEALTH_INFO_ID", SortType.DESC).limit(2).build();

        assertSame(previous,
                service.findBySeqUserIdAndLowerSeqHealthInfoId(100L, 42L, options));
    }

    /** 月次グラフには指定期間の日別集計をそのまま渡す。 */
    @Test
    void returnsDailyCountsForMonthlyGraph() {
        var from = LocalDateTime.of(2026, 1, 1, 0, 0);
        var to = from.plusMonths(1).minusSeconds(1);
        var counts = List.of(new CompositeMonthlyRegData());
        when(mapper.selectDailyHealthInfoCounts(from, to)).thenReturn(counts);
        assertEquals(counts, service.findMonthly(from, to));
    }

    /**
     * 指定ユーザの未削除の情報を、健康情報IDの降順で最新1件に絞ることを確認する。
     */
    @Test
    void findsLatestUndeletedHealthInfoForSpecifiedUser() {
        HealthInfo healthInfo = new HealthInfo();
        healthInfo.setSeqHealthInfoId(100L);
        healthInfo.setSeqUserId(42L);
        healthInfo.setDeleteFlag(false);
        when(mapper.selectByExample(any(HealthInfoExample.class)))
                .thenReturn(List.of(healthInfo));

        assertSame(healthInfo, service.findLatestBySeqUserId(42L).orElseThrow());

        BoundSql boundSql = selectedBoundSql();
        String sql = normalizedSql(boundSql);
        assertAll(
                () -> assertTrue(sql.endsWith(
                        "WHERE ( SEQ_USER_ID = ? AND DELETE_FLAG = ? ) ORDER BY SEQ_HEALTH_INFO_ID DESC LIMIT ?"),
                        sql),
                () -> assertEquals(List.of(42L, false, 1), boundValues(boundSql)));
    }

    /**
     * 未削除の健康情報が取得できないときに、最新情報の検索結果が空になることを確認する。
     */
    @Test
    void returnsEmptyWhenUserHasNoUndeletedHealthInfo() {
        when(mapper.selectByExample(any(HealthInfoExample.class)))
                .thenReturn(List.of());

        assertTrue(service.findLatestBySeqUserId(42L).isEmpty());
        verify(mapper).selectByExample(any(HealthInfoExample.class));
    }

    /**
     * ユーザの健康情報を絞り込む際、削除済みの除外と指定された並び順・件数上限がSQLに含まれることを確認する。
     */
    @Test
    void userSearchExcludesDeletedHealthInfoAndKeepsOrderingAndLimit() {
        HealthInfo healthInfo = new HealthInfo();
        healthInfo.setDeleteFlag(false);
        List<HealthInfo> healthInfos = List.of(healthInfo);
        when(mapper.selectByExample(any(HealthInfoExample.class)))
                .thenReturn(healthInfos);
        SelectOption option = new SelectOptionBuilder()
                .orderBy("SEQ_HEALTH_INFO_ID", SortType.DESC).limit(2).build();

        assertSame(healthInfos, service.findBySeqUserId(42L, option));

        BoundSql boundSql = selectedBoundSql();
        String sql = normalizedSql(boundSql);
        assertAll(
                () -> assertTrue(sql.endsWith(
                        "WHERE ( SEQ_USER_ID = ? AND DELETE_FLAG = ? ) ORDER BY SEQ_HEALTH_INFO_ID DESC LIMIT ?"),
                        sql),
                () -> assertEquals(List.of(42L, false, 2), boundValues(boundSql)));
    }

    /**
     * 期間と未削除の条件で絞り込んだ結果に対し、並び順とページングが適用されることを確認する。
     */
    @Test
    void periodSearchFiltersActiveInformationBeforePaging() {
        LocalDateTime from = LocalDateTime.of(2026, 1, 1, 0, 0);
        LocalDateTime to = from.plusMonths(1);
        SelectOption option = new SelectOptionBuilder()
                .orderBy("HEALTH_INFO_REG_DATE", SortType.DESC)
                .pageable(PageRequest.of(2, 10)).build();

        service.findBySeqUserIdBetweenHealthInfoRegDate(42L, from, to, option);

        BoundSql boundSql = selectedBoundSql();
        String sql = normalizedSql(boundSql);
        assertAll(
                () -> assertTrue(sql.contains(
                        "WHERE ( SEQ_USER_ID = ? AND HEALTH_INFO_REG_DATE BETWEEN ? AND ? AND DELETE_FLAG = ? )"),
                        sql),
                () -> assertTrue(
                        sql.endsWith("ORDER BY HEALTH_INFO_REG_DATE DESC, SEQ_HEALTH_INFO_ID DESC LIMIT ?, ?"),
                        sql),
                () -> assertEquals(List.of(42L, from, to, false, 20L, 10),
                        boundValues(boundSql)));
    }

    /**
     * ユーザIDが未指定でも、期間と未削除の条件がSQLに含まれることを確認する。
     */
    @Test
    void periodSearchStillFiltersActiveInformationWhenUserIsNotSpecified() {
        LocalDateTime from = LocalDateTime.of(2026, 1, 1, 0, 0);
        LocalDateTime to = from.plusMonths(1);
        SelectOption option = new SelectOptionBuilder()
                .orderBy("HEALTH_INFO_REG_DATE", SortType.ASC).build();

        service.findBySeqUserIdBetweenHealthInfoRegDate(null, from, to, option);

        BoundSql boundSql = selectedBoundSql();
        String sql = normalizedSql(boundSql);
        assertAll(
                () -> assertTrue(sql.contains(
                        "WHERE ( HEALTH_INFO_REG_DATE BETWEEN ? AND ? AND DELETE_FLAG = ? )"),
                        sql),
                () -> assertFalse(sql.contains("SEQ_USER_ID = ?"), sql),
                () -> assertEquals(List.of(from, to, false), boundValues(boundSql)));
    }

    /**
     * 期間内の件数には、指定ユーザの未削除の健康情報だけが含まれることを確認する。
     */
    @Test
    void periodCountOnlyCountsActiveInformationForTheUser() {
        LocalDateTime from = LocalDateTime.of(2026, 1, 1, 0, 0);
        LocalDateTime to = from.plusDays(1);

        service.countBySeqUserIdBetweenHealthInfoRegDate(42L, from, to);

        BoundSql boundSql = countedBoundSql();
        String sql = normalizedSql(boundSql);
        assertAll(
                () -> assertTrue(sql.startsWith("SELECT COUNT(*) FROM HEALTH_INFO WHERE"),
                        sql),
                () -> assertTrue(sql.contains(
                        "SEQ_USER_ID = ? AND HEALTH_INFO_REG_DATE BETWEEN ? AND ? AND DELETE_FLAG = ?"),
                        sql),
                () -> assertEquals(List.of(42L, from, to, false), boundValues(boundSql)));
    }

    /**
     * 健康情報IDによる検索に所有者と未削除の条件を併用することを確認する。
     */
    @Test
    void idSearchOnlyReturnsActiveInformationOwnedByTheUser() {
        service.findByHealthInfoIdAndSeqUserId(100L, 42L);

        BoundSql boundSql = selectedBoundSql();
        String sql = normalizedSql(boundSql);
        assertAll(
                () -> assertTrue(sql.contains(
                        "WHERE ( SEQ_HEALTH_INFO_ID = ? AND SEQ_USER_ID = ? AND DELETE_FLAG = ? )"),
                        sql),
                () -> assertEquals(List.of(100L, 42L, false), boundValues(boundSql)));
    }

    /**
     * 健康情報IDやユーザIDを省略しても、未削除の条件で件数を取得することを確認する。
     *
     * @param healthInfoId
     *     件数取得に使う健康情報ID。省略時は {@code null}
     * @param userId
     *     件数取得に使うユーザID。省略時は {@code null}
     */
    @ParameterizedTest
    @CsvSource(value = { "100,42", "100,null", "null,42",
            "null,null" }, nullValues = "null")
    void idCountOnlyCountsActiveInformationEvenWhenIdsAreOmitted(Long healthInfoId,
            Long userId) {
        service.countByHealthInfoIdAndSeqUserId(healthInfoId, userId);

        BoundSql boundSql = countedBoundSql();
        String sql = normalizedSql(boundSql);
        List<Object> expectedValues = new ArrayList<>();
        if (healthInfoId != null) {
            expectedValues.add(healthInfoId);
        }
        if (userId != null) {
            expectedValues.add(userId);
        }
        expectedValues.add(false);
        assertAll(
                () -> assertTrue(sql.startsWith("SELECT COUNT(*) FROM HEALTH_INFO WHERE"),
                        sql),
                () -> assertTrue(sql.contains("DELETE_FLAG = ?"), sql),
                () -> assertEquals(healthInfoId != null,
                        sql.contains("SEQ_HEALTH_INFO_ID = ?")),
                () -> assertEquals(userId != null, sql.contains("SEQ_USER_ID = ?")),
                () -> assertEquals(expectedValues, boundValues(boundSql)));
    }

    /**
     * 指定IDより前の未削除データを、同一ユーザ内で健康情報IDの降順に1件取得する条件を確認する。
     */
    @Test
    void previousIdSearchOnlyUsesActiveInformationAndKeepsSelectionRules() {
        when(mapper.selectByExample(any(HealthInfoExample.class)))
                .thenReturn(List.of());
        SelectOption option = new SelectOptionBuilder()
                .orderBy("SEQ_HEALTH_INFO_ID", SortType.DESC).limit(1).build();

        assertNull(service.findBySeqUserIdAndLowerSeqHealthInfoId(100L, 42L, option));

        BoundSql boundSql = selectedBoundSql();
        String sql = normalizedSql(boundSql);
        assertAll(
                () -> assertTrue(sql.contains(
                        "WHERE ( SEQ_HEALTH_INFO_ID < ? AND SEQ_USER_ID = ? AND DELETE_FLAG = ? )"),
                        sql),
                () -> assertTrue(sql.endsWith("ORDER BY SEQ_HEALTH_INFO_ID DESC LIMIT ?"),
                        sql),
                () -> assertEquals(List.of(100L, 42L, false, 1), boundValues(boundSql)));
    }

    /**
     * レコード取得時の条件をMapperから捕捉し、SQLに展開する。
     *
     * @return レコード取得用のSQLとバインド情報
     */
    private BoundSql selectedBoundSql() {
        ArgumentCaptor<HealthInfoExample> captor = ArgumentCaptor
                .forClass(HealthInfoExample.class);
        verify(mapper).selectByExample(captor.capture());
        return boundSql("selectByExample", captor.getValue());
    }

    /**
     * 件数取得時の条件をMapperから捕捉し、SQLに展開する。
     *
     * @return 件数取得用のSQLとバインド情報
     */
    private BoundSql countedBoundSql() {
        ArgumentCaptor<HealthInfoExample> captor = ArgumentCaptor
                .forClass(HealthInfoExample.class);
        verify(mapper).countByExample(captor.capture());
        return boundSql("countByExample", captor.getValue());
    }

    /**
     * 捕捉した検索条件を、実際のMapper定義を使ってSQLに展開する。
     *
     * @param statement
     *     Mapper内のステートメント名
     * @param example
     *     サービスが組み立てた検索条件
     * @return 展開済みのSQLとバインド情報
     */
    private BoundSql boundSql(String statement, HealthInfoExample example) {
        Configuration configuration = new Configuration();
        configuration.addMapper(HealthInfoMapper.class);
        return configuration
                .getMappedStatement(HealthInfoMapper.class.getName() + "." + statement)
                .getBoundSql(example);
    }

    /**
     * SQLの空白と英字の大文字・小文字を揃え、比較しやすくする。
     *
     * @param boundSql
     *     Mapperで展開されたSQLとバインド情報
     * @return 空白を圧縮し、大文字に統一したSQL
     */
    private String normalizedSql(BoundSql boundSql) {
        return boundSql.getSql().replaceAll("\\s+", " ").trim()
                .toUpperCase(Locale.ROOT);
    }

    /**
     * SQLのプレースホルダーに渡る値を出現順に取り出す。
     *
     * @param boundSql
     *     Mapperで展開されたSQLとバインド情報
     * @return SQLへのバインド値のリスト
     */
    private List<Object> boundValues(BoundSql boundSql) {
        return boundSql.getParameterMappings().stream()
                .map(ParameterMapping::getValue)
                .toList();
    }

}
