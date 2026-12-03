package jp.co.ha.business.db.crud.read.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.db.SelectOption.SortType;
import jp.co.ha.business.cache.BmiRangeMtCacheComponent;
import jp.co.ha.business.cache.RootRoleMtCacheComponent;
import jp.co.ha.business.db.crud.read.ApiLogSearchService;
import jp.co.ha.business.db.crud.read.BatchJobSearchService;
import jp.co.ha.business.db.crud.read.BmiRangeMtSearchService;
import jp.co.ha.business.db.crud.read.HealthInfoFileSettingSearchService;
import jp.co.ha.business.db.crud.read.InquiryManagementSelectService;
import jp.co.ha.business.db.crud.read.InquiryStatusMtSearchService;
import jp.co.ha.business.db.crud.read.InquiryTypeMtSearchService;
import jp.co.ha.business.db.crud.read.NewsInfoSearchService;
import jp.co.ha.business.db.crud.read.RootLoginInfoSearchService;
import jp.co.ha.business.db.crud.read.RootRoleMtSearchService;
import jp.co.ha.business.db.crud.read.RootUserNoteInfoSearchService;
import jp.co.ha.business.db.crud.read.UserHealthGoalSelectService;
import jp.co.ha.business.db.crud.read.UserRecoveryTokenSearchService;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.entity.ApiLog;
import jp.co.ha.db.entity.ApiLogExample;
import jp.co.ha.db.entity.BmiRangeMt;
import jp.co.ha.db.entity.BmiRangeMtExample;
import jp.co.ha.db.entity.HealthInfoFileSettingKey;
import jp.co.ha.db.entity.InquiryManagementExample;
import jp.co.ha.db.entity.InquiryStatusMt;
import jp.co.ha.db.entity.InquiryStatusMtExample;
import jp.co.ha.db.entity.InquiryTypeMt;
import jp.co.ha.db.entity.InquiryTypeMtExample;
import jp.co.ha.db.entity.NewsInfo;
import jp.co.ha.db.entity.NewsInfoExample;
import jp.co.ha.db.entity.RootRoleMt;
import jp.co.ha.db.entity.RootRoleMtExample;
import jp.co.ha.db.entity.RootUserNoteInfo;
import jp.co.ha.db.entity.RootUserNoteInfoExample;
import jp.co.ha.db.entity.UserHealthGoal;
import jp.co.ha.db.entity.UserHealthGoalExample;
import jp.co.ha.db.entity.UserRecoveryToken;
import jp.co.ha.db.entity.UserRecoveryTokenExample;
import jp.co.ha.db.entity.custom.CustomJobData;
import jp.co.ha.db.mapper.ApiLogMapper;
import jp.co.ha.db.mapper.BmiRangeMtMapper;
import jp.co.ha.db.mapper.HealthInfoFileSettingMapper;
import jp.co.ha.db.mapper.InquiryManagementMapper;
import jp.co.ha.db.mapper.InquiryStatusMtMapper;
import jp.co.ha.db.mapper.InquiryTypeMtMapper;
import jp.co.ha.db.mapper.NewsInfoMapper;
import jp.co.ha.db.mapper.RootLoginInfoMapper;
import jp.co.ha.db.mapper.RootRoleMtMapper;
import jp.co.ha.db.mapper.RootUserNoteInfoMapper;
import jp.co.ha.db.mapper.UserHealthGoalMapper;
import jp.co.ha.db.mapper.UserRecoveryTokenMapper;
import jp.co.ha.db.mapper.custom.CustomJobMapper;

/**
 * 検索サービスが検索条件を組み立て、マッパーの結果を返すことを検証する。
 *
 * @version 1.0.0
 */
public class AdditionalSearchServicesTest {

    /**
     * API通信ログの一覧が有効なデータを指定順で取得することを検証する。
     */
    @Test
    void findsApiLogInRequestedOrder() {
        ApiLogMapper mapper = mock(ApiLogMapper.class);
        ApiLogSearchService service = new ApiLogSearchServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        ApiLog entity = new ApiLog();
        when(mapper.selectByExample(any(ApiLogExample.class))).thenReturn(List.of(entity));
        SelectOption options = new SelectOptionBuilder().orderBy("SEQ_API_LOG_ID", SortType.DESC)
                .pageable(PageRequest.of(2, 10)).build();

        assertEquals(List.of(entity), service.findAll(options));

        ArgumentCaptor<ApiLogExample> example = ArgumentCaptor.forClass(ApiLogExample.class);
        verify(mapper).selectByExample(example.capture());
        assertEquals("SEQ_API_LOG_ID DESC", example.getValue().getOrderByClause());
        assertEquals(options.getPageable(), example.getValue().getPageable());
        var criteria = example.getValue().getOredCriteria().getFirst().getAllCriteria();
        assertEquals(List.of("DELETE_FLAG ="), criteria.stream()
                .map(ApiLogExample.Criterion::getCondition).toList());
        assertEquals(List.of(false), criteria.stream()
                .map(ApiLogExample.Criterion::getValue).toList());
    }

    /**
     * お知らせの一覧が有効なデータを指定順で取得することを検証する。
     */
    @Test
    void findsNewsInfoInRequestedOrder() {
        NewsInfoMapper mapper = mock(NewsInfoMapper.class);
        NewsInfoSearchService service = new NewsInfoSearchServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        NewsInfo entity = new NewsInfo();
        when(mapper.selectByExample(any(NewsInfoExample.class))).thenReturn(List.of(entity));
        SelectOption options = new SelectOptionBuilder().orderBy("SEQ_NEWS_INFO_ID", SortType.DESC)
                .pageable(PageRequest.of(2, 10)).build();

        assertEquals(List.of(entity), service.findAll(options));

        ArgumentCaptor<NewsInfoExample> example = ArgumentCaptor.forClass(NewsInfoExample.class);
        verify(mapper).selectByExample(example.capture());
        assertEquals("SEQ_NEWS_INFO_ID DESC", example.getValue().getOrderByClause());
        assertEquals(options.getPageable(), example.getValue().getPageable());
        var criteria = example.getValue().getOredCriteria().getFirst().getAllCriteria();
        assertEquals(List.of("DELETE_FLAG ="), criteria.stream()
                .map(NewsInfoExample.Criterion::getCondition).toList());
        assertEquals(List.of(false), criteria.stream()
                .map(NewsInfoExample.Criterion::getValue).toList());
    }

    /**
     * 問い合わせステータスマスタの一覧が有効なデータを指定順で取得することを検証する。
     */
    @Test
    void findsInquiryStatusMtInRequestedOrder() {
        InquiryStatusMtMapper mapper = mock(InquiryStatusMtMapper.class);
        InquiryStatusMtSearchService service = new InquiryStatusMtSearchServiceImpl();
        ReflectionTestUtils.setField(service, "inquiryStatusMtMapper", mapper);
        InquiryStatusMt entity = new InquiryStatusMt();
        when(mapper.selectByExample(any(InquiryStatusMtExample.class))).thenReturn(List.of(entity));
        SelectOption options = new SelectOptionBuilder().orderBy("SEQ_INQUIRY_STATUS_MT_ID", SortType.DESC)
                .pageable(PageRequest.of(2, 10)).build();

        assertEquals(List.of(entity), service.findAll(options));

        ArgumentCaptor<InquiryStatusMtExample> example = ArgumentCaptor.forClass(InquiryStatusMtExample.class);
        verify(mapper).selectByExample(example.capture());
        assertEquals("SEQ_INQUIRY_STATUS_MT_ID DESC", example.getValue().getOrderByClause());
        var criteria = example.getValue().getOredCriteria().getFirst().getAllCriteria();
        assertEquals(List.of("DELETE_FLAG ="), criteria.stream()
                .map(InquiryStatusMtExample.Criterion::getCondition).toList());
        assertEquals(List.of(false), criteria.stream()
                .map(InquiryStatusMtExample.Criterion::getValue).toList());
    }

    /**
     * 問い合わせ種別マスタの一覧が有効なデータを指定順で取得することを検証する。
     */
    @Test
    void findsInquiryTypeMtInRequestedOrder() {
        InquiryTypeMtMapper mapper = mock(InquiryTypeMtMapper.class);
        InquiryTypeMtSearchService service = new InquiryTypeMtSearchServiceImpl();
        ReflectionTestUtils.setField(service, "inquiryTypeMtMapper", mapper);
        InquiryTypeMt entity = new InquiryTypeMt();
        when(mapper.selectByExample(any(InquiryTypeMtExample.class))).thenReturn(List.of(entity));
        SelectOption options = new SelectOptionBuilder().orderBy("SEQ_INQUIRY_TYPE_MT_ID", SortType.DESC)
                .pageable(PageRequest.of(2, 10)).build();

        assertEquals(List.of(entity), service.findAll(options));

        ArgumentCaptor<InquiryTypeMtExample> example = ArgumentCaptor.forClass(InquiryTypeMtExample.class);
        verify(mapper).selectByExample(example.capture());
        assertEquals("SEQ_INQUIRY_TYPE_MT_ID DESC", example.getValue().getOrderByClause());
        var criteria = example.getValue().getOredCriteria().getFirst().getAllCriteria();
        assertEquals(List.of("DELETE_FLAG ="), criteria.stream()
                .map(InquiryTypeMtExample.Criterion::getCondition).toList());
        assertEquals(List.of(false), criteria.stream()
                .map(InquiryTypeMtExample.Criterion::getValue).toList());
    }

    /**
     * 管理者メモの一覧が有効なデータを指定順で取得することを検証する。
     */
    @Test
    void findsRootUserNoteInfoInRequestedOrder() {
        RootUserNoteInfoMapper mapper = mock(RootUserNoteInfoMapper.class);
        RootUserNoteInfoSearchService service = new RootUserNoteInfoSearchServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        RootUserNoteInfo entity = new RootUserNoteInfo();
        when(mapper.selectByExample(any(RootUserNoteInfoExample.class))).thenReturn(List.of(entity));
        SelectOption options = new SelectOptionBuilder().orderBy("SEQ_ROOT_USER_NOTE_INFO_ID", SortType.DESC)
                .pageable(PageRequest.of(2, 10)).build();

        assertEquals(List.of(entity), service.findBySeqLoginId(12L, options));

        ArgumentCaptor<RootUserNoteInfoExample> example = ArgumentCaptor.forClass(RootUserNoteInfoExample.class);
        verify(mapper).selectByExample(example.capture());
        assertEquals("SEQ_ROOT_USER_NOTE_INFO_ID DESC", example.getValue().getOrderByClause());
        assertEquals(options.getPageable(), example.getValue().getPageable());
        var criteria = example.getValue().getOredCriteria().getFirst().getAllCriteria();
        assertEquals(List.of("SEQ_ROOT_LOGIN_INFO_ID =", "DELETE_FLAG ="), criteria.stream()
                .map(RootUserNoteInfoExample.Criterion::getCondition).toList());
        assertEquals(List.of(12L, false), criteria.stream()
                .map(RootUserNoteInfoExample.Criterion::getValue).toList());
    }

    /**
     * バッチ履歴の要求ページと総件数がデータ取得に反映されることを検証する。
     */
    @Test
    void readsJobPageAndCount() {
        CustomJobMapper mapper = mock(CustomJobMapper.class);
        BatchJobSearchService service = new BatchJobSearchServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        PageRequest page = PageRequest.of(2, 10);
        CustomJobData execution = new CustomJobData();
        when(mapper.selectPageable(page)).thenReturn(List.of(execution));
        when(mapper.count()).thenReturn(23L);

        assertEquals(List.of(execution), service.findAll(new SelectOptionBuilder().pageable(page).build()));
        assertEquals(23L, service.count());
    }

    /**
     * BMI範囲の検索を繰り返した際に同じ有効データをキャッシュから参照することを検証する。
     */
    @Test
    void reusesCachedBmiRangesForIdLookups() {
        BmiRangeMtMapper mapper = mock(BmiRangeMtMapper.class);
        BmiRangeMtSearchService service = new BmiRangeMtSearchServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        ReflectionTestUtils.setField(service, "cacheComponent", new BmiRangeMtCacheComponent());
        BmiRangeMt range = new BmiRangeMt();
        range.setSeqBmiRangeMtId(7L);
        when(mapper.selectByExample(any(BmiRangeMtExample.class))).thenReturn(List.of(range));

        assertEquals(Optional.of(range), service.findById(7L));
        assertTrue(service.findById(8L).isEmpty());

        ArgumentCaptor<BmiRangeMtExample> example = ArgumentCaptor.forClass(BmiRangeMtExample.class);
        verify(mapper, times(1)).selectByExample(example.capture());
        assertEquals(false, example.getValue().getOredCriteria().getFirst().getAllCriteria().getFirst().getValue());
    }

    /**
     * 権限マスタをキャッシュから参照し、要求された権限だけを返すことを検証する。
     */
    @Test
    void filtersCachedRolesByRoleName() {
        RootRoleMtMapper mapper = mock(RootRoleMtMapper.class);
        RootRoleMtSearchService service = new RootRoleMtSearchServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        ReflectionTestUtils.setField(service, "cacheComponent", new RootRoleMtCacheComponent());
        RootRoleMt admin = new RootRoleMt();
        admin.setRole("ADMIN");
        RootRoleMt viewer = new RootRoleMt();
        viewer.setRole("VIEWER");
        when(mapper.selectByExample(any(RootRoleMtExample.class))).thenReturn(List.of(admin, viewer));

        assertEquals(List.of(viewer), service.findByRoles(List.of("VIEWER")));
        assertEquals(List.of(admin), service.findByRoles(List.of("ADMIN")));

        ArgumentCaptor<RootRoleMtExample> example = ArgumentCaptor.forClass(RootRoleMtExample.class);
        verify(mapper, times(1)).selectByExample(example.capture());
        assertEquals(false, example.getValue().getOredCriteria().getFirst().getAllCriteria().getFirst().getValue());
    }

    /**
     * ファイル設定が存在しない場合に空の結果を返し、検索にユーザIDを使うことを検証する。
     */
    @Test
    void readsFileSettingsByUserId() {
        HealthInfoFileSettingMapper mapper = mock(HealthInfoFileSettingMapper.class);
        HealthInfoFileSettingSearchService service = new HealthInfoFileSettingSearchServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);

        assertTrue(service.findById(33L).isEmpty());

        ArgumentCaptor<HealthInfoFileSettingKey> key = ArgumentCaptor.forClass(HealthInfoFileSettingKey.class);
        verify(mapper).selectByPrimaryKey(key.capture());
        assertEquals(33L, key.getValue().getSeqUserId());
    }

    /**
     * ログインIDが指定されていないときの検索ではDBアクセスが不要であることを検証する。
     */
    @Test
    void skipsRootLoginLookupWithoutId() {
        RootLoginInfoMapper mapper = mock(RootLoginInfoMapper.class);
        RootLoginInfoSearchService service = new RootLoginInfoSearchServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);

        assertTrue(service.findById(null).isEmpty());

        verifyNoInteractions(mapper);
    }

    /**
     * 有効な健康目標をユーザIDと削除フラグで絞り込むことを検証する。
     */
    @Test
    void readsActiveUserGoal() {
        UserHealthGoalMapper mapper = mock(UserHealthGoalMapper.class);
        UserHealthGoalSelectService service = new UserHealthGoalSelectServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        UserHealthGoal goal = new UserHealthGoal();
        when(mapper.selectByExample(any(UserHealthGoalExample.class))).thenReturn(List.of(goal));

        assertEquals(Optional.of(goal), service.findEnableById(42L));

        ArgumentCaptor<UserHealthGoalExample> example = ArgumentCaptor.forClass(UserHealthGoalExample.class);
        verify(mapper).selectByExample(example.capture());
        var criteria = example.getValue().getOredCriteria().getFirst().getAllCriteria();
        assertEquals(List.of("SEQ_USER_ID =", "DELETE_FLAG ="),
                criteria.stream().map(UserHealthGoalExample.Criterion::getCondition).toList());
        assertEquals(List.of(42L, false),
                criteria.stream().map(UserHealthGoalExample.Criterion::getValue).toList());
    }

    /**
     * 回復トークンの検索に発行後1時間の有効期限とユーザIDが反映されることを検証する。
     */
    @Test
    void restrictsRecoveryTokenToValidIssuanceWindow() {
        UserRecoveryTokenMapper mapper = mock(UserRecoveryTokenMapper.class);
        UserRecoveryTokenSearchService service = new UserRecoveryTokenSearchServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        UserRecoveryToken token = new UserRecoveryToken();
        when(mapper.selectByExample(any(UserRecoveryTokenExample.class))).thenReturn(List.of(token));
        LocalDateTime before = DateTimeUtil.getSysDate().minusHours(1);

        assertEquals(Optional.of(token), service.findBySeqUserIdAndTokenAndValidTokenCreateDate(42L, "test-token"));

        LocalDateTime after = DateTimeUtil.getSysDate().minusHours(1);
        ArgumentCaptor<UserRecoveryTokenExample> example = ArgumentCaptor.forClass(UserRecoveryTokenExample.class);
        verify(mapper).selectByExample(example.capture());
        var criteria = example.getValue().getOredCriteria().getFirst().getAllCriteria();
        assertEquals(List.of("SEQ_USER_ID =", "TOKEN =", "TOKEN_CREATE_DATE >", "DELETE_FLAG ="),
                criteria.stream().map(UserRecoveryTokenExample.Criterion::getCondition).toList());
        assertEquals(42L, criteria.get(0).getValue());
        assertEquals("test-token", criteria.get(1).getValue());
        LocalDateTime cutoff = (LocalDateTime) criteria.get(2).getValue();
        assertTrue(cutoff.compareTo(before) >= 0 && cutoff.compareTo(after) <= 0);
        assertEquals(false, criteria.get(3).getValue());
    }

    /**
     * 問い合わせの存在確認が指定IDの有効なデータ件数に基づくことを検証する。
     */
    @Test
    void readsInquiryExistenceFromActiveRecordCount() {
        InquiryManagementMapper mapper = mock(InquiryManagementMapper.class);
        InquiryManagementSelectService service = new InquiryManagementSelectServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        when(mapper.countByExample(any(InquiryManagementExample.class))).thenReturn(1L);

        assertTrue(service.isExistBySeqInquiryMngId(42L));

        ArgumentCaptor<InquiryManagementExample> example = ArgumentCaptor.forClass(InquiryManagementExample.class);
        verify(mapper).countByExample(example.capture());
        var criteria = example.getValue().getOredCriteria().getFirst().getAllCriteria();
        assertEquals(List.of("SEQ_INQUIRY_MNG_ID =", "DELETE_FLAG ="),
                criteria.stream().map(InquiryManagementExample.Criterion::getCondition).toList());
        assertEquals(List.of(42L, false),
                criteria.stream().map(InquiryManagementExample.Criterion::getValue).toList());
    }
}
