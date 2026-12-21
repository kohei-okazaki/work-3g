package jp.co.ha.business.db.crud.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.mapping.BoundSql;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.data.domain.PageRequest;

import jp.co.ha.common.crypt.Crypter;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.db.SelectOption.SortType;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.dto.CompositeMonthlyRegData;
import jp.co.ha.db.dto.CompositeUser;
import jp.co.ha.db.entity.DashboardUserInfo;
import jp.co.ha.db.mapper.DashboardUserInfoMapper;

/**
 * 利用者の検索条件と管理一覧のページ指定、API利用判定のSQLとバインド値を検証する。
 *
 * @version 1.0.0
 */
public class DashboardUserInfoSearchServiceImplTest {

    /**
     * ID未指定時は検索せず、API利用条件に該当する行がなければ通常検索に切り替えない。
     */
    @Test
    void returnsEmptyWithoutFallingBackToUnrestrictedLookup() {
        var mapper = mock(DashboardUserInfoMapper.class);
        var service = new DashboardUserInfoSearchServiceImpl(null, mapper);
        assertTrue(service.findById(null).isEmpty());
        verifyNoInteractions(mapper);
        assertTrue(service.findApiUsableById(12L).isEmpty());
        verify(mapper).findApiUsableById(eq(12L), any());
        verifyNoMoreInteractions(mapper);
    }

    /**
     * メール検索と存在確認はどちらも暗号化したアドレスと未削除条件で絞り込む。
     *
     * @param exists
     *     有効な登録の有無
     */
    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    void looksUpActiveUsersByEncryptedAddress(boolean exists) {
        var mapper = mock(DashboardUserInfoMapper.class);
        var crypter = mock(Crypter.class);
        var service = new DashboardUserInfoSearchServiceImpl(crypter, mapper);
        String address = "search@example.test";
        var user = new DashboardUserInfo();
        when(crypter.encrypt(address)).thenReturn("encrypted");
        when(mapper.findActiveByMailAddress("encrypted"))
                .thenReturn(exists ? user : null);
        when(mapper.countActiveByMailAddress("encrypted")).thenReturn(exists ? 1L : 0L);

        assertSame(exists ? user : null, service.findByMailAddress(address).orElse(null));
        assertEquals(exists, service.existsByMailAddress(address));

        verify(mapper).findActiveByMailAddress("encrypted");
        verify(mapper).countActiveByMailAddress("encrypted");
    }

    /**
     * 件数検索ではユーザIDの指定にかかわらず削除済みを除外する。
     */
    @Test
    void countsAllOrOneActiveUser() {
        var mapper = mock(DashboardUserInfoMapper.class);
        var service = new DashboardUserInfoSearchServiceImpl(null, mapper);
        when(mapper.countActive(any())).thenReturn(5L, 1L);
        assertEquals(5L, service.countBySeqUserId(null));
        assertEquals(1L, service.countBySeqUserId(12L));
        verify(mapper).countActive(null);
        verify(mapper).countActive(12L);
    }

    /**
     * 管理一覧のページと並び順、詳細のユーザIDをそれぞれの検索に引き継ぐ。
     */
    @Test
    void searchesUserDetailsAndOrderedPage() {
        var mapper = mock(DashboardUserInfoMapper.class);
        var service = new DashboardUserInfoSearchServiceImpl(null, mapper);
        var user = new CompositeUser();
        var page = PageRequest.of(2, 5);
        var options = new SelectOptionBuilder().orderBy("SEQ_USER_ID", SortType.DESC)
                .pageable(page).build();
        when(mapper.findActiveDetails(options)).thenReturn(List.of(user));
        when(mapper.findActiveDetail(12L)).thenReturn(user);

        assertEquals(List.of(user), service.findAll(options));
        assertSame(user, service.findWithSettingsById(12L).orElseThrow());

        verify(mapper).findActiveDetails(options);
        verify(mapper).findActiveDetail(12L);
    }

    /**
     * 年をまたぐ月次集計で検索期間の両端を維持する。
     */
    @Test
    void preservesMonthlyRegistrationRange() {
        var mapper = mock(DashboardUserInfoMapper.class);
        var service = new DashboardUserInfoSearchServiceImpl(null, mapper);
        var from = LocalDateTime.of(2025, 12, 1, 0, 0);
        var to = from.plusMonths(2);
        var month = new CompositeMonthlyRegData(null, null);
        when(mapper.selectUserByRegDate(from, to)).thenReturn(List.of(month));
        assertEquals(List.of(month), service.findMonthly(from, to));
    }

    /**
     * API利用可能ユーザの検索には、未削除と当日以降のパスワード有効期限が必要であることを確認する。
     *
     * @param systemDateTime
     *     当日の始端または終端を表すシステム日時
     */
    @ParameterizedTest
    @ValueSource(strings = { "2030-01-02T00:00:00", "2030-01-02T23:59:59" })
    void onlySearchesUndeletedUsersWhosePasswordIsValidToday(String systemDateTime) {
        DashboardUserInfoMapper mapper = mock(DashboardUserInfoMapper.class);
        DashboardUserInfoSearchServiceImpl service = new DashboardUserInfoSearchServiceImpl(null, mapper);
        DashboardUserInfo user = new DashboardUserInfo();
        user.setSeqUserId(1L);
        when(mapper.findApiUsableById(eq(1L), any())).thenReturn(user);

        LocalDateTime now = LocalDateTime.parse(systemDateTime);
        try (MockedStatic<DateTimeUtil> dateTime = mockStatic(DateTimeUtil.class)) {
            dateTime.when(DateTimeUtil::getSysDate).thenReturn(now);
            assertSame(user, service.findApiUsableById(1L).orElseThrow());
        }

        verify(mapper).findApiUsableById(1L, now.toLocalDate());
        verifyNoMoreInteractions(mapper);
        BoundSql boundSql = MapperSql.capture(DashboardUserInfoMapper.class, mapper);
        String sql = boundSql.getSql().replaceAll("\\s+", " ").trim();
        List<Object> values = MapperSql.values(boundSql);
        assertAll(
                () -> assertTrue(sql.endsWith(
                        "WHERE DELETE_FLAG = FALSE AND SEQ_USER_ID = ? AND PASSWORD_EXPIRE >= ?"),
                        sql),
                () -> assertEquals(List.of(1L, now.toLocalDate()), values));
    }
}
