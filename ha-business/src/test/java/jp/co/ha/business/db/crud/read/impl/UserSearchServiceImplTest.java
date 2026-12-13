package jp.co.ha.business.db.crud.read.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.data.domain.PageRequest;

import jp.co.ha.common.crypt.Crypter;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.db.SelectOption.SortType;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.entity.User;
import jp.co.ha.db.entity.UserExample;
import jp.co.ha.db.entity.UserKey;
import jp.co.ha.db.entity.custom.CompositeMonthlyRegData;
import jp.co.ha.db.entity.custom.CompositeUser;
import jp.co.ha.db.mapper.UserMapper;
import jp.co.ha.db.mapper.custom.CompositeMonthlyMapper;
import jp.co.ha.db.mapper.custom.CompositeUserMapper;

/**
 * 利用者の検索条件と管理一覧のページ指定、API利用判定のSQLとバインド値を検証する。
 *
 * @version 1.0.0
 */
public class UserSearchServiceImplTest {

    /**
     * ID未指定時は検索せず、API利用条件に該当する行がなければ通常検索に切り替えない。
     */
    @Test
    void returnsEmptyWithoutFallingBackToUnrestrictedLookup() {
        var mapper = mock(UserMapper.class);
        var service = new UserSearchServiceImpl(null, mapper, null, null);
        assertTrue(service.findById(null).isEmpty());
        verifyNoInteractions(mapper);
        assertTrue(service.findApiUsableById(12L).isEmpty());
        verify(mapper).selectByExample(any());
        verifyNoMoreInteractions(mapper);
    }

    /**
     * メール検索と存在確認はどちらも暗号化したアドレスと未削除条件で絞り込む。
     *
     * @param exists
     *     有効な登録の有無
     */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void looksUpActiveUsersByEncryptedAddress(boolean exists) {
        var mapper = mock(UserMapper.class);
        var crypter = mock(Crypter.class);
        var service = new UserSearchServiceImpl(crypter, mapper, null, null);
        String address = "search@example.test";
        var user = new User();
        when(crypter.encrypt(address)).thenReturn("encrypted");
        when(mapper.selectByExample(any())).thenReturn(exists ? List.of(user) : List.of());
        when(mapper.countByExample(any())).thenReturn(exists ? 1L : 0L);

        assertSame(exists ? user : null, service.findByMailAddress(address).orElse(null));
        assertEquals(exists, service.isExistByMailAddress(address));

        var examples = ArgumentCaptor.forClass(UserExample.class);
        verify(mapper).selectByExample(examples.capture());
        verify(mapper).countByExample(examples.capture());
        for (var example : examples.getAllValues()) {
            assertEquals(1, example.getOredCriteria().size());
            var criteria = example.getOredCriteria().getFirst().getAllCriteria();
            assertEquals(List.of("MAIL_ADDRESS =", "DELETE_FLAG ="),
                    criteria.stream().map(UserExample.Criterion::getCondition).toList());
            assertEquals(List.of("encrypted", false),
                    criteria.stream().map(UserExample.Criterion::getValue).toList());
        }
    }

    /**
     * 件数検索では利用者IDの指定にかかわらず削除済みを除外する。
     */
    @Test
    void countsAllOrOneActiveUser() {
        var mapper = mock(UserMapper.class);
        var service = new UserSearchServiceImpl(null, mapper, null, null);
        when(mapper.countByExample(any())).thenReturn(5L, 1L);
        assertEquals(5L, service.countBySeqUserId(null));
        assertEquals(1L, service.countBySeqUserId(12L));
        var examples = ArgumentCaptor.forClass(UserExample.class);
        verify(mapper, times(2)).countByExample(examples.capture());
        var conditions = examples.getAllValues().stream()
                .map(example -> example.getOredCriteria().getFirst().getAllCriteria().stream()
                        .map(UserExample.Criterion::getValue).toList()).toList();
        assertEquals(List.of(List.of(false), List.of(12L, false)), conditions);
    }

    /**
     * 管理一覧のページと並び順、詳細の利用者IDをそれぞれの検索に引き継ぐ。
     */
    @Test
    void searchesUserDetailsAndOrderedPage() {
        var mapper = mock(CompositeUserMapper.class);
        var service = new UserSearchServiceImpl(null, null, mapper, null);
        var user = new CompositeUser();
        var page = PageRequest.of(2, 5);
        var options = new SelectOptionBuilder().orderBy("SEQ_USER_ID", SortType.DESC).pageable(page).build();
        when(mapper.selectAll(any())).thenReturn(List.of(user));
        when(mapper.selectByPrimaryKey(any())).thenReturn(user);

        assertEquals(List.of(user), service.findAll(options));
        assertSame(user, service.findCompositUserById(12L).orElseThrow());

        var example = ArgumentCaptor.forClass(UserExample.class);
        verify(mapper).selectAll(example.capture());
        assertEquals(page, example.getValue().getPageable());
        assertEquals("SEQ_USER_ID DESC", example.getValue().getOrderByClause());
        var key = ArgumentCaptor.forClass(UserKey.class);
        verify(mapper).selectByPrimaryKey(key.capture());
        assertEquals(12L, key.getValue().getSeqUserId());
    }

    /**
     * 年をまたぐ月次集計で検索期間の両端を維持する。
     */
    @Test
    void preservesMonthlyRegistrationRange() {
        var mapper = mock(CompositeMonthlyMapper.class);
        var service = new UserSearchServiceImpl(null, null, null, mapper);
        var from = LocalDateTime.of(2025, 12, 1, 0, 0);
        var to = from.plusMonths(2);
        var month = new CompositeMonthlyRegData();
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
        UserMapper mapper = mock(UserMapper.class);
        UserSearchServiceImpl service = new UserSearchServiceImpl(null, mapper, null, null);
        User user = new User();
        user.setSeqUserId(1L);
        when(mapper.selectByExample(any(UserExample.class))).thenReturn(List.of(user));

        LocalDateTime now = LocalDateTime.parse(systemDateTime);
        try (MockedStatic<DateTimeUtil> dateTime = mockStatic(DateTimeUtil.class)) {
            dateTime.when(DateTimeUtil::getSysDate).thenReturn(now);
            assertSame(user, service.findApiUsableById(1L).orElseThrow());
        }

        ArgumentCaptor<UserExample> captor = ArgumentCaptor.forClass(UserExample.class);
        verify(mapper).selectByExample(captor.capture());
        verify(mapper, never()).selectByPrimaryKey(any());

        Configuration configuration = new Configuration();
        configuration.addMapper(UserMapper.class);
        BoundSql boundSql = configuration
                .getMappedStatement(UserMapper.class.getName() + ".selectByExample")
                .getBoundSql(captor.getValue());
        String sql = boundSql.getSql().replaceAll("\\s+", " ").trim();
        List<Object> values = boundSql.getParameterMappings().stream()
                .map(ParameterMapping::getValue)
                .toList();

        assertAll(
                () -> assertTrue(sql.endsWith("WHERE ( SEQ_USER_ID = ? and DELETE_FLAG = ? and PASSWORD_EXPIRE >= ? )"), sql),
                () -> assertEquals(List.of(1L, false, now.toLocalDate()), values));
    }
}
