package jp.co.ha.business.db.crud.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.apache.ibatis.mapping.BoundSql;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageRequest;

import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.db.SelectOption.SortType;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.db.condition.CompositeHealthInfoKey;
import jp.co.ha.db.dto.CompositeHealthInfo;
import jp.co.ha.db.dto.CompositeMonthlyRegData;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.mapper.HealthInfoMapper;

/**
 * 健康情報の検索・件数取得が有効な情報に限定されることを、生成SQLとバインド値で確認する。
 *
 * @version 1.0.0
 */
public class HealthInfoSearchServiceImplTest {

    /** サービスから渡された検索・件数取得条件を捕捉するモック。 */
    private HealthInfoMapper mapper;
    /** 有効な健康情報に絞り込む検索サービスの検証対象。 */
    private HealthInfoSearchServiceImpl healthInfoSearchService;

    /**
     * 各テストで検索条件を捕捉できるようにMapperのモックを注入する。
     */
    @BeforeEach
    void setUp() {
        mapper = mock(HealthInfoMapper.class);
        healthInfoSearchService = new HealthInfoSearchServiceImpl(mapper);
    }

    /** 期間の片端が欠けている場合は対象なしとし、範囲を広げない。 */
    @Test
    void skipsIncompletePeriod() {
        var date = LocalDateTime.of(2026, 1, 1, 0, 0);
        var option = new SelectOptionBuilder().build();
        assertTrue(healthInfoSearchService.findBySeqUserIdBetweenHealthInfoRegDate(42L, null, date, option).isEmpty());
        assertTrue(healthInfoSearchService.findBySeqUserIdBetweenHealthInfoRegDate(42L, date, null, option).isEmpty());
        assertEquals(0L, healthInfoSearchService.countBySeqUserIdBetweenHealthInfoRegDate(42L, null, date));
        assertEquals(0L, healthInfoSearchService.countBySeqUserIdBetweenHealthInfoRegDate(42L, date, null));
        verifyNoInteractions(mapper);
    }

    /** 健康情報IDと所有者のユーザIDのどちらかが欠けていれば明細を検索しない。 */
    @Test
    void skipsIncompleteDetailKey() {
        assertNull(healthInfoSearchService.findHealthInfoDetail(100L, null));
        assertNull(healthInfoSearchService.findHealthInfoDetail(null, 42L));
        verifyNoInteractions(mapper);
    }

    /**
     * 健康情報の詳細取得ではユーザIDも検索キーに含める。
     */
    @Test
    void restrictsHealthInfoDetailToItsOwner() {
        var detail = new CompositeHealthInfo(null, null, null, null, null, null, null, null, null, null,
                null, null, null, null);
        when(mapper.findActiveDetail(any(CompositeHealthInfoKey.class)))
                .thenReturn(detail);

        assertSame(detail, healthInfoSearchService.findHealthInfoDetail(100L, 42L));

        var key = ArgumentCaptor.forClass(CompositeHealthInfoKey.class);
        verify(mapper).findActiveDetail(key.capture());
        assertEquals(100L, key.getValue().seqHealthInfoId());
        assertEquals(42L, key.getValue().seqUserId());
    }

    /**
     * 健康情報の詳細一覧では指定ページと登録日時の降順を維持する。
     */
    @Test
    void pagesHealthInfoDetailsByRegistrationDate() {
        var options = new SelectOptionBuilder()
                .orderBy("HEALTH_INFO_REG_DATE", SortType.DESC)
                .pageable(PageRequest.of(2, 10)).build();
        var details = List.of(new CompositeHealthInfo(null, null, null, null, null, null, null, null, null, null, null, null, null, null));
        when(mapper.findActiveDetails(options)).thenReturn(details);

        assertEquals(details, healthInfoSearchService.findHealthInfoDetailList(options));

        verify(mapper).findActiveDetails(options);
    }

    /**
     * 前回の健康情報がある場合は降順の先頭を返す。
     */
    @Test
    void returnsMostRecentPreviousHealthInfo() {
        var previous = new HealthInfo();
        previous.setSeqHealthInfoId(99L);
        when(mapper.findPreviousActiveByUserId(eq(100L), eq(42L), any()))
                .thenReturn(List.of(previous, new HealthInfo()));
        var options = new SelectOptionBuilder()
                .orderBy("SEQ_HEALTH_INFO_ID", SortType.DESC).limit(2).build();

        assertSame(previous,
                healthInfoSearchService.findBySeqUserIdAndLowerSeqHealthInfoId(100L, 42L, options));
    }

    /** 月次グラフには指定期間の日別集計をそのまま渡す。 */
    @Test
    void returnsDailyCountsForMonthlyGraph() {
        var from = LocalDateTime.of(2026, 1, 1, 0, 0);
        var to = from.plusMonths(1).minusSeconds(1);
        var counts = List.of(new CompositeMonthlyRegData(null, null));
        when(mapper.selectDailyHealthInfoCounts(from, to)).thenReturn(counts);
        assertEquals(counts, healthInfoSearchService.findMonthly(from, to));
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
        when(mapper.findLatestActiveByUserId(42L))
                .thenReturn(healthInfo);

        assertSame(healthInfo, healthInfoSearchService.findLatestBySeqUserId(42L).orElseThrow());

        BoundSql boundSql = MapperSql.capture(HealthInfoMapper.class, mapper);
        String sql = normalizedSql(boundSql);
        assertAll(
                () -> assertTrue(sql.endsWith(
                        "WHERE DELETE_FLAG = FALSE AND SEQ_USER_ID = ? ORDER BY SEQ_HEALTH_INFO_ID DESC LIMIT 1"),
                        sql),
                () -> assertEquals(List.of(42L), MapperSql.values(boundSql)));
    }

    /**
     * 未削除の健康情報が取得できないときに、最新情報の検索結果が空になることを確認する。
     */
    @Test
    void returnsEmptyWhenUserHasNoUndeletedHealthInfo() {
        when(mapper.findLatestActiveByUserId(42L))
                .thenReturn(null);

        assertTrue(healthInfoSearchService.findLatestBySeqUserId(42L).isEmpty());
        verify(mapper).findLatestActiveByUserId(42L);
    }

    /**
     * ユーザの健康情報を絞り込む際、削除済みの除外と指定された並び順・件数上限がSQLに含まれることを確認する。
     */
    @Test
    void userSearchExcludesDeletedHealthInfoAndKeepsOrderingAndLimit() {
        HealthInfo healthInfo = new HealthInfo();
        healthInfo.setDeleteFlag(false);
        List<HealthInfo> healthInfos = List.of(healthInfo);
        when(mapper.findActiveByUserId(eq(42L), any()))
                .thenReturn(healthInfos);
        SelectOption option = new SelectOptionBuilder()
                .orderBy("SEQ_HEALTH_INFO_ID", SortType.DESC).limit(2).build();

        assertSame(healthInfos, healthInfoSearchService.findBySeqUserId(42L, option));

        BoundSql boundSql = MapperSql.capture(HealthInfoMapper.class, mapper);
        String sql = normalizedSql(boundSql);
        assertAll(
                () -> assertTrue(sql.endsWith(
                        "WHERE DELETE_FLAG = FALSE AND SEQ_USER_ID = ? ORDER BY SEQ_HEALTH_INFO_ID DESC LIMIT ?"),
                        sql),
                () -> assertEquals(List.of(42L, 2), MapperSql.values(boundSql)));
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

        healthInfoSearchService.findBySeqUserIdBetweenHealthInfoRegDate(42L, from, to, option);

        BoundSql boundSql = MapperSql.capture(HealthInfoMapper.class, mapper);
        String sql = normalizedSql(boundSql);
        assertAll(
                () -> assertTrue(sql.contains(
                        "WHERE DELETE_FLAG = FALSE AND SEQ_USER_ID = ? AND HEALTH_INFO_REG_DATE BETWEEN ? AND ?"),
                        sql),
                () -> assertTrue(
                        sql.endsWith("ORDER BY HEALTH_INFO_REG_DATE DESC, SEQ_HEALTH_INFO_ID DESC LIMIT ?, ?"),
                        sql),
                () -> assertEquals(List.of(42L, from, to, 20L, 10),
                        MapperSql.values(boundSql)));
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

        healthInfoSearchService.findBySeqUserIdBetweenHealthInfoRegDate(null, from, to, option);

        BoundSql boundSql = MapperSql.capture(HealthInfoMapper.class, mapper);
        String sql = normalizedSql(boundSql);
        assertAll(
                () -> assertTrue(sql.contains(
                        "WHERE DELETE_FLAG = FALSE AND HEALTH_INFO_REG_DATE BETWEEN ? AND ?"),
                        sql),
                () -> assertFalse(sql.contains("SEQ_USER_ID = ?"), sql),
                () -> assertEquals(List.of(from, to), MapperSql.values(boundSql)));
    }

    /**
     * 期間内の件数には、指定ユーザの未削除の健康情報だけが含まれることを確認する。
     */
    @Test
    void periodCountOnlyCountsActiveInformationForTheUser() {
        LocalDateTime from = LocalDateTime.of(2026, 1, 1, 0, 0);
        LocalDateTime to = from.plusDays(1);

        healthInfoSearchService.countBySeqUserIdBetweenHealthInfoRegDate(42L, from, to);

        BoundSql boundSql = MapperSql.capture(HealthInfoMapper.class, mapper);
        String sql = normalizedSql(boundSql);
        assertAll(
                () -> assertTrue(sql.startsWith("SELECT COUNT(*) FROM HEALTH_INFO WHERE"),
                        sql),
                () -> assertTrue(sql.contains(
                        "DELETE_FLAG = FALSE AND SEQ_USER_ID = ? AND HEALTH_INFO_REG_DATE BETWEEN ? AND ?"),
                        sql),
                () -> assertEquals(List.of(42L, from, to), MapperSql.values(boundSql)));
    }

    /**
     * 健康情報IDによる検索に所有者と未削除の条件を併用することを確認する。
     */
    @Test
    void idSearchOnlyReturnsActiveInformationOwnedByTheUser() {
        healthInfoSearchService.findByHealthInfoIdAndSeqUserId(100L, 42L);

        BoundSql boundSql = MapperSql.capture(HealthInfoMapper.class, mapper);
        String sql = normalizedSql(boundSql);
        assertAll(
                () -> assertTrue(sql.contains(
                        "WHERE DELETE_FLAG = FALSE AND SEQ_HEALTH_INFO_ID = ? AND SEQ_USER_ID = ?"),
                        sql),
                () -> assertEquals(List.of(100L, 42L), MapperSql.values(boundSql)));
    }

    /**
     * 健康情報IDやユーザIDを省略しても、未削除の条件で件数を取得することを確認する。
     *
     * @param seqHealthInfoId
     *     件数取得に使う健康情報ID。省略時は {@code null}
     * @param seqUserId
     *     件数取得に使うユーザID。省略時は {@code null}
     */
    @ParameterizedTest
    @CsvSource(value = { "100,42", "100,null", "null,42",
            "null,null" }, nullValues = "null")
    void idCountOnlyCountsActiveInformationEvenWhenIdsAreOmitted(Long seqHealthInfoId,
            Long seqUserId) {
        healthInfoSearchService.countByHealthInfoIdAndSeqUserId(seqHealthInfoId, seqUserId);

        BoundSql boundSql = MapperSql.capture(HealthInfoMapper.class, mapper);
        String sql = normalizedSql(boundSql);
        List<Object> expectedValues = new ArrayList<>();
        if (seqHealthInfoId != null) {
            expectedValues.add(seqHealthInfoId);
        }
        if (seqUserId != null) {
            expectedValues.add(seqUserId);
        }
        assertAll(
                () -> assertTrue(sql.startsWith("SELECT COUNT(*) FROM HEALTH_INFO WHERE"),
                        sql),
                () -> assertTrue(sql.contains("DELETE_FLAG = FALSE"), sql),
                () -> assertEquals(seqHealthInfoId != null,
                        sql.contains("SEQ_HEALTH_INFO_ID = ?")),
                () -> assertEquals(seqUserId != null, sql.contains("SEQ_USER_ID = ?")),
                () -> assertEquals(expectedValues, MapperSql.values(boundSql)));
    }

    /**
     * 指定IDより前の未削除データを、同一ユーザ内で健康情報IDの降順に1件取得する条件を確認する。
     */
    @Test
    void previousIdSearchOnlyUsesActiveInformationAndKeepsSelectionRules() {
        when(mapper.findPreviousActiveByUserId(eq(100L), eq(42L), any()))
                .thenReturn(List.of());
        SelectOption option = new SelectOptionBuilder()
                .orderBy("SEQ_HEALTH_INFO_ID", SortType.DESC).limit(1).build();

        assertNull(healthInfoSearchService.findBySeqUserIdAndLowerSeqHealthInfoId(100L, 42L, option));

        BoundSql boundSql = MapperSql.capture(HealthInfoMapper.class, mapper);
        String sql = normalizedSql(boundSql);
        assertAll(
                () -> assertTrue(sql.contains(
                        "WHERE DELETE_FLAG = FALSE AND SEQ_HEALTH_INFO_ID < ? AND SEQ_USER_ID = ?"),
                        sql),
                () -> assertTrue(sql.endsWith("ORDER BY SEQ_HEALTH_INFO_ID DESC LIMIT ?"),
                        sql),
                () -> assertEquals(List.of(100L, 42L, 1), MapperSql.values(boundSql)));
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
}
