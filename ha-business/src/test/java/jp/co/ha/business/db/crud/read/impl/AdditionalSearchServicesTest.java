package jp.co.ha.business.db.crud.read.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.cache.autoconfigure.CacheAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cache.CacheManager;
import org.springframework.data.domain.PageRequest;

import com.github.benmanes.caffeine.cache.Ticker;

import jp.co.ha.business.cache.BmiRangeMtCacheComponent;
import jp.co.ha.business.cache.RootRoleMtCacheComponent;
import jp.co.ha.business.component.InquiryComponent.Status;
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
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.db.SelectOption.SortType;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.config.DbCacheConfig;
import jp.co.ha.db.entity.ApiLog;
import jp.co.ha.db.entity.ApiLogExample;
import jp.co.ha.db.entity.BmiRangeMt;
import jp.co.ha.db.entity.BmiRangeMtExample;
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
import jp.co.ha.db.entity.custom.CompositeInquiry;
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
import jp.co.ha.db.mapper.custom.CompositeInquriyMapper;
import jp.co.ha.db.mapper.custom.CustomJobMapper;

/**
 * 検索サービスが検索条件を組み立て、マッパーの結果を返すことを検証する。
 *
 * @version 1.0.0
 */
public class AdditionalSearchServicesTest {

    /**
     * お知らせ件数は未削除分に限定し、ID指定時だけ対象を絞る。
     */
    @Test
    void countsActiveNewsWithAndWithoutId() {
        var mapper = mock(NewsInfoMapper.class);
        var service = new NewsInfoSearchServiceImpl(mapper);
        when(mapper.countByExample(any(NewsInfoExample.class))).thenReturn(7L, 1L);

        assertEquals(7L, service.countBySeqNewsInfoId(null));
        assertEquals(1L, service.countBySeqNewsInfoId(42L));

        var examples = ArgumentCaptor.forClass(NewsInfoExample.class);
        verify(mapper, times(2)).countByExample(examples.capture());
        var all = examples.getAllValues().getFirst().getOredCriteria().getFirst()
                .getAllCriteria();
        assertEquals(1, all.size());
        assertEquals("DELETE_FLAG =", all.getFirst().getCondition());
        assertEquals(false, all.getFirst().getValue());
        var byId = examples.getValue().getOredCriteria().getFirst().getAllCriteria();
        assertEquals(List.of("SEQ_NEWS_INFO_ID =", "DELETE_FLAG ="),
                byId.stream().map(NewsInfoExample.Criterion::getCondition).toList());
        assertEquals(List.of(42L, false),
                byId.stream().map(NewsInfoExample.Criterion::getValue).toList());
    }

    /**
     * 問い合わせ一覧では指定ページと並び順を結合検索に引き継ぐ。
     */
    @Test
    void pagesInquiriesInRequestedOrder() {
        var mapper = mock(CompositeInquriyMapper.class);
        var service = new InquiryManagementSelectServiceImpl(null, mapper);
        var options = new SelectOptionBuilder()
                .orderBy("SEQ_INQUIRY_MNG_ID", SortType.DESC)
                .pageable(PageRequest.of(1, 20)).build();
        var inquiries = List.of(new CompositeInquiry());
        when(mapper.selectAll(any(InquiryManagementExample.class))).thenReturn(inquiries);

        assertEquals(inquiries, service.findAll(options));

        var example = ArgumentCaptor.forClass(InquiryManagementExample.class);
        verify(mapper).selectAll(example.capture());
        assertEquals("SEQ_INQUIRY_MNG_ID DESC", example.getValue().getOrderByClause());
        assertEquals(options.getPageable(), example.getValue().getPageable());
    }

    /**
     * 複数の対応状態を指定した場合も削除済みの問い合わせを集計対象から外す。
     */
    @Test
    void countsActiveInquiriesInRequestedStatuses() {
        var mapper = mock(InquiryManagementMapper.class);
        var service = new InquiryManagementSelectServiceImpl(mapper, null);
        when(mapper.countByExample(any(InquiryManagementExample.class))).thenReturn(3L);

        assertEquals(3L,
                service.countByStatusList(Status.NOT_STARTED, Status.IN_PROGRESS));

        var example = ArgumentCaptor.forClass(InquiryManagementExample.class);
        verify(mapper).countByExample(example.capture());
        var criteria = example.getValue().getOredCriteria().getFirst().getAllCriteria();
        assertEquals(List.of("INQUIRY_STATUS in", "DELETE_FLAG ="),
                criteria.stream().map(InquiryManagementExample.Criterion::getCondition)
                        .toList());
        assertEquals(List.of(List.of("00", "01"), false),
                criteria.stream().map(InquiryManagementExample.Criterion::getValue)
                        .toList());
    }

    /**
     * 状態配列が未指定の場合は通常の全件集計と同じく未削除条件だけを使う。
     */
    @Test
    void countsAllActiveInquiriesWithoutStatusFilter() {
        var mapper = mock(InquiryManagementMapper.class);
        var service = new InquiryManagementSelectServiceImpl(mapper, null);
        when(mapper.countByExample(any(InquiryManagementExample.class))).thenReturn(5L);

        assertEquals(5L, service.count());
        assertEquals(5L, service.countByStatusList((Status[]) null));

        var examples = ArgumentCaptor.forClass(InquiryManagementExample.class);
        verify(mapper, times(2)).countByExample(examples.capture());
        for (var example : examples.getAllValues()) {
            var criteria = example.getOredCriteria().getFirst().getAllCriteria();
            assertEquals(1, criteria.size());
            assertEquals("DELETE_FLAG =", criteria.getFirst().getCondition());
            assertEquals(false, criteria.getFirst().getValue());
        }
    }

    /**
     * 未削除の問い合わせがゼロ件なら存在しないと判定する。
     */
    @Test
    void rejectsMissingInquiry() {
        var mapper = mock(InquiryManagementMapper.class);
        var service = new InquiryManagementSelectServiceImpl(mapper, null);
        when(mapper.countByExample(any(InquiryManagementExample.class))).thenReturn(0L);

        assertFalse(service.isExistBySeqInquiryMngId(42L));
        verify(mapper).countByExample(any(InquiryManagementExample.class));
    }

    /**
     * API通信ログの一覧が有効なデータを指定順で取得することを検証する。
     */
    @Test
    void findsApiLogInRequestedOrder() {
        ApiLogMapper mapper = mock(ApiLogMapper.class);
        ApiLogSearchService service = new ApiLogSearchServiceImpl(mapper);
        ApiLog entity = new ApiLog();
        when(mapper.selectByExample(any(ApiLogExample.class)))
                .thenReturn(List.of(entity));
        SelectOption options = new SelectOptionBuilder()
                .orderBy("SEQ_API_LOG_ID", SortType.DESC)
                .pageable(PageRequest.of(2, 10)).build();

        assertEquals(List.of(entity), service.findAll(options));

        ArgumentCaptor<ApiLogExample> example = ArgumentCaptor
                .forClass(ApiLogExample.class);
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
        NewsInfoSearchService service = new NewsInfoSearchServiceImpl(mapper);
        NewsInfo entity = new NewsInfo();
        when(mapper.selectByExample(any(NewsInfoExample.class)))
                .thenReturn(List.of(entity));
        SelectOption options = new SelectOptionBuilder()
                .orderBy("SEQ_NEWS_INFO_ID", SortType.DESC)
                .pageable(PageRequest.of(2, 10)).build();

        assertEquals(List.of(entity), service.findAll(options));

        ArgumentCaptor<NewsInfoExample> example = ArgumentCaptor
                .forClass(NewsInfoExample.class);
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
        InquiryStatusMtSearchService service = new InquiryStatusMtSearchServiceImpl(
                mapper);
        InquiryStatusMt entity = new InquiryStatusMt();
        when(mapper.selectByExample(any(InquiryStatusMtExample.class)))
                .thenReturn(List.of(entity));
        SelectOption options = new SelectOptionBuilder()
                .orderBy("SEQ_INQUIRY_STATUS_MT_ID", SortType.DESC)
                .pageable(PageRequest.of(2, 10)).build();

        assertEquals(List.of(entity), service.findAll(options));

        ArgumentCaptor<InquiryStatusMtExample> example = ArgumentCaptor
                .forClass(InquiryStatusMtExample.class);
        verify(mapper).selectByExample(example.capture());
        assertEquals("SEQ_INQUIRY_STATUS_MT_ID DESC",
                example.getValue().getOrderByClause());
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
        InquiryTypeMtSearchService service = new InquiryTypeMtSearchServiceImpl(mapper);
        InquiryTypeMt entity = new InquiryTypeMt();
        when(mapper.selectByExample(any(InquiryTypeMtExample.class)))
                .thenReturn(List.of(entity));
        SelectOption options = new SelectOptionBuilder()
                .orderBy("SEQ_INQUIRY_TYPE_MT_ID", SortType.DESC)
                .pageable(PageRequest.of(2, 10)).build();

        assertEquals(List.of(entity), service.findAll(options));

        ArgumentCaptor<InquiryTypeMtExample> example = ArgumentCaptor
                .forClass(InquiryTypeMtExample.class);
        verify(mapper).selectByExample(example.capture());
        assertEquals("SEQ_INQUIRY_TYPE_MT_ID DESC",
                example.getValue().getOrderByClause());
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
        RootUserNoteInfoSearchService service = new RootUserNoteInfoSearchServiceImpl(
                mapper);
        RootUserNoteInfo entity = new RootUserNoteInfo();
        when(mapper.selectByExample(any(RootUserNoteInfoExample.class)))
                .thenReturn(List.of(entity));
        SelectOption options = new SelectOptionBuilder()
                .orderBy("SEQ_ROOT_USER_NOTE_INFO_ID", SortType.DESC)
                .pageable(PageRequest.of(2, 10)).build();

        assertEquals(List.of(entity), service.findBySeqLoginId(12L, options));

        ArgumentCaptor<RootUserNoteInfoExample> example = ArgumentCaptor
                .forClass(RootUserNoteInfoExample.class);
        verify(mapper).selectByExample(example.capture());
        assertEquals("SEQ_ROOT_USER_NOTE_INFO_ID DESC",
                example.getValue().getOrderByClause());
        assertEquals(options.getPageable(), example.getValue().getPageable());
        var criteria = example.getValue().getOredCriteria().getFirst().getAllCriteria();
        assertEquals(List.of("SEQ_ROOT_LOGIN_INFO_ID =", "DELETE_FLAG ="),
                criteria.stream()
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
        BatchJobSearchService service = new BatchJobSearchServiceImpl(mapper);
        PageRequest page = PageRequest.of(2, 10);
        CustomJobData execution = new CustomJobData();
        when(mapper.selectPageable(page)).thenReturn(List.of(execution));
        when(mapper.count()).thenReturn(23L);

        assertEquals(List.of(execution),
                service.findAll(new SelectOptionBuilder().pageable(page).build()));
        assertEquals(23L, service.count());
    }

    /**
     * BMI範囲の検索を繰り返した際に同じ有効データをキャッシュから参照することを検証する。
     */
    @Test
    void reusesCachedBmiRangesForIdLookups() {
        BmiRangeMtMapper mapper = mock(BmiRangeMtMapper.class);
        BmiRangeMt range = new BmiRangeMt();
        range.setSeqBmiRangeMtId(7L);
        when(mapper.selectByExample(any(BmiRangeMtExample.class)))
                .thenReturn(List.of(range));

        masterCacheContext().withBean(BmiRangeMtMapper.class, () -> mapper)
                .withUserConfiguration(BmiRangeMtSearchServiceImpl.class,
                        BmiRangeMtCacheComponent.class)
                .run(context -> {
                    var service = context.getBean(BmiRangeMtSearchService.class);
                    assertEquals(Optional.of(range), service.findById(7L));
                    assertTrue(service.findById(8L).isEmpty());
                    assertEquals(List.of(range), service.findAll());
                    verify(mapper).selectByExample(any(BmiRangeMtExample.class));

                    var cache = context.getBean(CacheManager.class)
                            .getCache("bmiRangeMt");
                    assertNotNull(cache);
                    cache.clear();
                    assertEquals(List.of(range), service.findAll());
                    ArgumentCaptor<BmiRangeMtExample> example = ArgumentCaptor
                            .forClass(BmiRangeMtExample.class);
                    verify(mapper, times(2)).selectByExample(example.capture());
                    assertEquals(false,
                            example.getValue().getOredCriteria().getFirst()
                                    .getAllCriteria().getFirst().getValue());
                });
    }

    /**
     * 権限マスタをキャッシュから参照し、要求された権限だけを返すことを検証する。
     */
    @Test
    void filtersCachedRolesByRoleName() {
        RootRoleMtMapper mapper = mock(RootRoleMtMapper.class);
        RootRoleMt admin = new RootRoleMt();
        admin.setRole("ADMIN");
        RootRoleMt viewer = new RootRoleMt();
        viewer.setRole("VIEWER");
        when(mapper.selectByExample(any(RootRoleMtExample.class)))
                .thenReturn(List.of(admin, viewer));

        masterCacheContext().withBean(RootRoleMtMapper.class, () -> mapper)
                .withUserConfiguration(RootRoleMtSearchServiceImpl.class,
                        RootRoleMtCacheComponent.class)
                .run(context -> {
                    var service = context.getBean(RootRoleMtSearchService.class);
                    assertEquals(List.of(viewer), service.findByRoles(List.of("VIEWER")));
                    assertEquals(List.of(admin), service.findByRoles(List.of("ADMIN")));
                    assertEquals(List.of(admin, viewer), service.findAll());

                    ArgumentCaptor<RootRoleMtExample> example = ArgumentCaptor
                            .forClass(RootRoleMtExample.class);
                    verify(mapper).selectByExample(example.capture());
                    assertEquals(false,
                            example.getValue().getOredCriteria().getFirst()
                                    .getAllCriteria().getFirst().getValue());
                });
    }

    /**
     * DB取得の例外を呼び出し元に返し、次回は再検索して0件の結果も保持することを検証する。
     */
    @Test
    void retriesRoleLookupAfterFailureAndCachesEmptyList() {
        RootRoleMtMapper mapper = mock(RootRoleMtMapper.class);
        var failure = new IllegalStateException("test load failure");
        when(mapper.selectByExample(any(RootRoleMtExample.class))).thenThrow(failure)
                .thenReturn(List.of());

        masterCacheContext().withBean(RootRoleMtMapper.class, () -> mapper)
                .withUserConfiguration(RootRoleMtSearchServiceImpl.class,
                        RootRoleMtCacheComponent.class)
                .run(context -> {
                    var service = context.getBean(RootRoleMtSearchService.class);
                    assertSame(failure,
                            assertThrows(IllegalStateException.class, service::findAll));
                    assertEquals(List.of(), service.findByRoles(List.of("ADMIN")));
                    assertEquals(List.of(), service.findAll());
                    verify(mapper, times(2))
                            .selectByExample(any(RootRoleMtExample.class));
                });
    }

    /**
     * BMI範囲は登録から30分、管理者権限は90分で再取得され、読み出しで期限が延長されないことを検証する。
     */
    @Test
    void reloadsMastersAfterTheirOwnExpiry() {
        var elapsedNanos = new AtomicLong();
        BmiRangeMtMapper mapper = mock(BmiRangeMtMapper.class);
        var initialRange = new BmiRangeMt();
        initialRange.setSeqBmiRangeMtId(7L);
        var updatedRange = new BmiRangeMt();
        updatedRange.setSeqBmiRangeMtId(8L);
        when(mapper.selectByExample(any(BmiRangeMtExample.class)))
                .thenReturn(List.of(initialRange))
                .thenReturn(List.of(updatedRange));

        RootRoleMtMapper roleMapper = mock(RootRoleMtMapper.class);
        var initialRole = new RootRoleMt();
        initialRole.setRole("VIEWER");
        var updatedRole = new RootRoleMt();
        updatedRole.setRole("ADMIN");
        when(roleMapper.selectByExample(any(RootRoleMtExample.class)))
                .thenReturn(List.of(initialRole))
                .thenReturn(List.of(updatedRole));

        masterCacheContext().withBean(BmiRangeMtMapper.class, () -> mapper)
                .withBean(RootRoleMtMapper.class, () -> roleMapper)
                .withBean(Ticker.class, () -> elapsedNanos::get)
                .withUserConfiguration(BmiRangeMtSearchServiceImpl.class,
                        BmiRangeMtCacheComponent.class,
                        RootRoleMtSearchServiceImpl.class, RootRoleMtCacheComponent.class)
                .run(context -> {
                    var service = context.getBean(BmiRangeMtSearchService.class);
                    var roleService = context.getBean(RootRoleMtSearchService.class);
                    assertEquals(List.of(initialRange), service.findAll());
                    assertEquals(List.of(initialRole), roleService.findAll());
                    elapsedNanos.set(Duration.ofMinutes(30).toNanos() - 1);
                    assertEquals(Optional.of(initialRange), service.findById(7L));
                    elapsedNanos.incrementAndGet();
                    assertEquals(Optional.of(updatedRange), service.findById(8L));
                    assertEquals(List.of(initialRole), roleService.findAll());
                    verify(mapper, times(2))
                            .selectByExample(any(BmiRangeMtExample.class));

                    elapsedNanos.set(Duration.ofMinutes(90).toNanos() - 1);
                    assertEquals(List.of(initialRole),
                            roleService.findByRoles(List.of("VIEWER")));
                    elapsedNanos.incrementAndGet();
                    assertEquals(List.of(updatedRole),
                            roleService.findByRoles(List.of("ADMIN")));
                    verify(roleMapper, times(2))
                            .selectByExample(any(RootRoleMtExample.class));
                });
    }

    /**
     * DB接続を用意せず、本番のキャッシュ設定で業務サービスの呼び出しを検証する。
     *
     * @return キャッシュ自動構成を読み込むテストコンテキストの実行器
     */
    private ApplicationContextRunner masterCacheContext() {
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(CacheAutoConfiguration.class))
                .withUserConfiguration(DbCacheConfig.class);
    }

    /**
     * ファイル設定が存在しない場合に空の結果を返し、検索にユーザIDを使うことを検証する。
     */
    @Test
    void readsFileSettingsByUserId() {
        HealthInfoFileSettingMapper mapper = mock(HealthInfoFileSettingMapper.class);
        HealthInfoFileSettingSearchService service = new HealthInfoFileSettingSearchServiceImpl(
                mapper);

        assertTrue(service.findById(33L).isEmpty());

        verify(mapper).selectByPrimaryKey(33L);
    }

    /**
     * ログインIDが指定されていないときの検索ではDBアクセスが不要であることを検証する。
     */
    @Test
    void skipsRootLoginLookupWithoutId() {
        RootLoginInfoMapper mapper = mock(RootLoginInfoMapper.class);
        RootLoginInfoSearchService service = new RootLoginInfoSearchServiceImpl(mapper,
                null);

        assertTrue(service.findById(null).isEmpty());

        verifyNoInteractions(mapper);
    }

    /**
     * 有効な健康目標をユーザIDと削除フラグで絞り込むことを検証する。
     */
    @Test
    void readsActiveUserGoal() {
        UserHealthGoalMapper mapper = mock(UserHealthGoalMapper.class);
        UserHealthGoalSelectService service = new UserHealthGoalSelectServiceImpl(mapper);
        UserHealthGoal goal = new UserHealthGoal();
        when(mapper.selectByExample(any(UserHealthGoalExample.class)))
                .thenReturn(List.of(goal));

        assertEquals(Optional.of(goal), service.findEnableById(42L));

        ArgumentCaptor<UserHealthGoalExample> example = ArgumentCaptor
                .forClass(UserHealthGoalExample.class);
        verify(mapper).selectByExample(example.capture());
        var criteria = example.getValue().getOredCriteria().getFirst().getAllCriteria();
        assertEquals(List.of("SEQ_USER_ID =", "DELETE_FLAG ="),
                criteria.stream().map(UserHealthGoalExample.Criterion::getCondition)
                        .toList());
        assertEquals(List.of(42L, false),
                criteria.stream().map(UserHealthGoalExample.Criterion::getValue)
                        .toList());
    }

    /**
     * 回復トークンの検索に発行後1時間の有効期限とユーザIDが反映されることを検証する。
     */
    @Test
    void restrictsRecoveryTokenToValidIssuanceWindow() {
        UserRecoveryTokenMapper mapper = mock(UserRecoveryTokenMapper.class);
        UserRecoveryTokenSearchService service = new UserRecoveryTokenSearchServiceImpl(
                mapper);
        UserRecoveryToken token = new UserRecoveryToken();
        when(mapper.selectByExample(any(UserRecoveryTokenExample.class)))
                .thenReturn(List.of(token));
        LocalDateTime before = DateTimeUtil.getSysDate().minusHours(1);

        assertEquals(Optional.of(token), service
                .findBySeqUserIdAndTokenAndValidTokenCreateDate(42L, "test-token"));

        LocalDateTime after = DateTimeUtil.getSysDate().minusHours(1);
        ArgumentCaptor<UserRecoveryTokenExample> example = ArgumentCaptor
                .forClass(UserRecoveryTokenExample.class);
        verify(mapper).selectByExample(example.capture());
        var criteria = example.getValue().getOredCriteria().getFirst().getAllCriteria();
        assertEquals(
                List.of("SEQ_USER_ID =", "TOKEN =", "TOKEN_CREATE_DATE >",
                        "DELETE_FLAG ="),
                criteria.stream().map(UserRecoveryTokenExample.Criterion::getCondition)
                        .toList());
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
        InquiryManagementSelectService service = new InquiryManagementSelectServiceImpl(
                mapper, null);
        when(mapper.countByExample(any(InquiryManagementExample.class))).thenReturn(1L);

        assertTrue(service.isExistBySeqInquiryMngId(42L));

        ArgumentCaptor<InquiryManagementExample> example = ArgumentCaptor
                .forClass(InquiryManagementExample.class);
        verify(mapper).countByExample(example.capture());
        var criteria = example.getValue().getOredCriteria().getFirst().getAllCriteria();
        assertEquals(List.of("SEQ_INQUIRY_MNG_ID =", "DELETE_FLAG ="),
                criteria.stream().map(InquiryManagementExample.Criterion::getCondition)
                        .toList());
        assertEquals(List.of(42L, false),
                criteria.stream().map(InquiryManagementExample.Criterion::getValue)
                        .toList());
    }
}
