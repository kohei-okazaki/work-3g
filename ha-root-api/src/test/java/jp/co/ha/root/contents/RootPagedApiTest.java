package jp.co.ha.root.contents;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.beans.BeanUtils.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import jp.co.ha.business.api.service.ApiLogSearchService;
import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.dashboarduser.service.impl.DashboardUserListServiceImpl;
import jp.co.ha.business.db.crud.DashboardUserInfoSearchService;
import jp.co.ha.business.db.crud.HealthInfoSearchService;
import jp.co.ha.business.healthinfo.service.impl.AdminHealthQueryServiceImpl;
import jp.co.ha.business.inquiry.service.InquiryManagementService;
import jp.co.ha.business.job.service.BatchJobSearchService;
import jp.co.ha.business.news.dto.NewsDto;
import jp.co.ha.business.news.service.NewsPublicationService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.dto.CompositeHealthInfo;
import jp.co.ha.db.dto.CompositeInquiry;
import jp.co.ha.db.dto.CompositeUser;
import jp.co.ha.db.dto.CustomJobData;
import jp.co.ha.db.entity.ApiLog;
import jp.co.ha.db.entity.NewsInfo;
import jp.co.ha.root.base.BaseRootApiResponse;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.api.controller.ApiLogListApiController;
import jp.co.ha.root.contents.api.request.ApiLogListApiRequest;
import jp.co.ha.root.contents.api.service.ApiLogListApiService;
import jp.co.ha.root.contents.api.service.impl.ApiLogListApiServiceImpl;
import jp.co.ha.root.contents.dashboarduser.controller.DashboardUserListApiController;
import jp.co.ha.root.contents.dashboarduser.request.DashboardUserListApiRequest;
import jp.co.ha.root.contents.dashboarduser.service.DashboardUserListApiService;
import jp.co.ha.root.contents.dashboarduser.service.impl.DashboardUserListApiServiceImpl;
import jp.co.ha.root.contents.healthinfo.controller.HealthInfoListApiController;
import jp.co.ha.root.contents.healthinfo.request.HealthInfoListApiRequest;
import jp.co.ha.root.contents.healthinfo.service.HealthInfoListApiService;
import jp.co.ha.root.contents.healthinfo.service.impl.HealthInfoListApiServiceImpl;
import jp.co.ha.root.contents.inquiry.controller.InquiryListApiController;
import jp.co.ha.root.contents.inquiry.request.InquiryListApiRequest;
import jp.co.ha.root.contents.inquiry.service.InquiryListApiService;
import jp.co.ha.root.contents.inquiry.service.impl.InquiryListApiServiceImpl;
import jp.co.ha.root.contents.job.controller.JobListApiController;
import jp.co.ha.root.contents.job.request.JobListApiRequest;
import jp.co.ha.root.contents.job.service.JobListApiService;
import jp.co.ha.root.contents.job.service.impl.JobListApiServiceImpl;
import jp.co.ha.root.contents.news.controller.NewsListApiController;
import jp.co.ha.root.contents.news.request.NewsListApiRequest;
import jp.co.ha.root.contents.news.service.NewsListApiService;
import jp.co.ha.root.contents.news.service.impl.NewsListApiServiceImpl;
import jp.co.ha.root.type.RootApiResult;

/**
 * 管理者APIの一覧取得とサービスによる検索条件、項目変換、ページングを検証する。
 *
 * @version 1.0.0
 */
public class RootPagedApiTest {

    /**
     * 通信ログの日時とステータスを変換し、内部の管理項目を公開しない。
     *
     * @throws Exception
     *     HTTP要求の実行に失敗した場合
     */
    @Test
    void serializesCompletedApiLogOnDefaultPage() throws Exception {
        var search = mock(ApiLogSearchService.class);
        var log = new ApiLog();
        log.setSeqApiLogId(17L);
        log.setTransactionId("tx-17");
        log.setApiName("sample");
        log.setHttpMethod("POST");
        log.setUrl("/sample");
        log.setBody("{}");
        log.setDetail("created");
        log.setHttpStatus(201);
        log.setRequestDate(LocalDateTime.of(2024, 12, 31, 23, 59, 59));
        log.setResponseDate(LocalDateTime.of(2025, 1, 1, 0, 0));
        log.setDeleteFlag(false);
        when(search.findAll(any(SelectOption.class))).thenReturn(List.of(log));
        when(search.countBySeqApiLogId(null)).thenReturn(1L);

        apiLogMvc(search).perform(get("/api/root/apidata"))
                .andExpect(status().isOk())
                .andExpect(content()
                        .json("""
                                {"result":"0","api_log_list":[{"seq_api_log_id":17,"transaction_id":"tx-17",
                                "api_name":"sample","http_method":"POST","url":"/sample","body":"{}",
                                "http_status":201,"detail":"created","request_date":"2024/12/31 23:59:59",
                                "response_date":"2025/01/01 00:00:00"}],
                                "paging":{"current_page_num":0,"total_record_num":1}}
                                """))
                .andExpect(jsonPath("$.api_log_list[0].seq_user_id").doesNotExist())
                .andExpect(jsonPath("$.api_log_list[0].delete_flag").doesNotExist());
    }

    /**
     * ページ番号の両端を受け付け、該当なしの場合も配列を返す。
     *
     * @param page
     *     検索ページ
     * @throws Exception
     *     HTTP要求の実行に失敗した場合
     */
    @ParameterizedTest
    @ValueSource(ints = { 0, 999999999 })
    void preservesEmptyApiLogPage(int page) throws Exception {
        var search = mock(ApiLogSearchService.class);
        apiLogMvc(search)
                .perform(get("/api/root/apidata").param("page", Integer.toString(page)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.api_log_list").isArray())
                .andExpect(jsonPath("$.api_log_list").isEmpty())
                .andExpect(jsonPath("$.paging.total_record_num").value(0))
                .andExpect(jsonPath("$.paging.current_page_num").value(page));
        var selection = ArgumentCaptor.forClass(SelectOption.class);
        verify(search).findAll(selection.capture());
        assertEquals(30L * page, selection.getValue().getPageable().getOffset());
    }

    /**
     * ページ番号の範囲外では検索を実行しない。
     *
     * @param page
     *     範囲外のページ番号
     * @throws Exception
     *     HTTP要求の実行に失敗した場合
     */
    @ParameterizedTest
    @ValueSource(strings = { "-1", "1000000000" })
    void rejectsInvalidApiLogPage(String page) throws Exception {
        var search = mock(ApiLogSearchService.class);
        apiLogMvc(search).perform(get("/api/root/apidata").param("page", page))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"result":"1","errors":[{"message":"page is positive"}]}
                        """, JsonCompareMode.STRICT));
        verifyNoInteractions(search);
    }

    /**
     * 範囲外の HTTP ステータスを含む通信ログの内容をエラー応答に含めない。
     *
     * @param code
     *     範囲外の値
     * @throws Exception
     *     HTTP要求の実行に失敗した場合
     */
    @ParameterizedTest
    @ValueSource(ints = { 99, 600, 999 })
    void hidesApiLogOnConversionFailure(int code) throws Exception {
        var search = mock(ApiLogSearchService.class);
        var log = new ApiLog();
        log.setBody("internal");
        log.setHttpStatus(code);
        when(search.findAll(any(SelectOption.class))).thenReturn(List.of(log));
        apiLogMvc(search).perform(get("/api/root/apidata"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().json("""
                        {"result":"1","errors":[{"message":"unexpected error."}]}
                        """, JsonCompareMode.STRICT));
        verify(search, never()).countBySeqApiLogId(any());
    }

    /**
     * 運用概要で集計する独自の HTTP コードを含む一覧も開けることを確認する。
     *
     * @param code
     *     通信ログに保存したステータス
     * @throws Exception
     *     HTTP 要求の実行に失敗した場合
     */
    @ParameterizedTest
    @ValueSource(ints = { 100, 399, 400, 499, 500, 599 })
    void returnsNumericStatusForOverviewLogs(int code) throws Exception {
        var search = mock(ApiLogSearchService.class);
        var log = new ApiLog();
        log.setHttpStatus(code);
        when(search.findAll(any(SelectOption.class))).thenReturn(List.of(log));
        when(search.countBySeqApiLogId(null)).thenReturn(1L);
        apiLogMvc(search).perform(get("/api/root/apidata"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.api_log_list[0].http_status").value(code));
    }

    /**
     * APIログのステータスコード、降順ソート、ページングを一覧に反映する。
     */
    @Test
    void listsApiLogsByDescendingId() {
        ApiLogSearchService search = mock(ApiLogSearchService.class);
        ApiLog log = new ApiLog();
        log.setSeqApiLogId(17L);
        log.setHttpStatus(404);
        ApiLog pendingLog = new ApiLog();
        pendingLog.setSeqApiLogId(16L);
        when(search.findAll(any(SelectOption.class)))
                .thenReturn(List.of(log, pendingLog));
        when(search.countBySeqApiLogId(null)).thenReturn(12L);
        ApiLogListApiService service = new ApiLogListApiServiceImpl(search);
        var properties = mock(ApplicationProperties.class);
        when(properties.apiPage()).thenReturn(5);
        var controller = new ApiLogListApiController(properties, null, service);

        var body = assertSecondPage(controller.list(new ApiLogListApiRequest(), 1),
                "apidata");

        assertEquals(17L, body.getApiLogList().getFirst().getSeqApiLogId());
        assertEquals(HttpStatus.NOT_FOUND.value(),
                body.getApiLogList().getFirst().getHttpStatus());
        assertNull(body.getApiLogList().get(1).getHttpStatus());
        var selection = ArgumentCaptor.forClass(SelectOption.class);
        verify(search).findAll(selection.capture());
        assertSelection(selection.getValue(), "SEQ_API_LOG_ID DESC");
    }

    /**
     * 利用者の真偽値をAPIのフラグ値へ変換する。
     */
    @Test
    void listsDashboardUsersWithWireFlagValues() {
        DashboardUserInfoSearchService dashboardUserSearch = mock(DashboardUserInfoSearchService.class);
        CompositeUser dashboardUser = new CompositeUser();
        dashboardUser.setSeqUserId(42L);
        dashboardUser.setDeleteFlag(false);
        dashboardUser.setHeaderFlag(true);
        dashboardUser.setFooterFlag(false);
        dashboardUser.setMaskFlag(true);
        dashboardUser.setEnclosureCharFlag(false);
        when(dashboardUserSearch.findAll(any(SelectOption.class))).thenReturn(List.of(dashboardUser));
        when(dashboardUserSearch.countBySeqUserId(null)).thenReturn(12L);
        DashboardUserListApiService dashboardUserListApiService =
                new DashboardUserListApiServiceImpl(new DashboardUserListServiceImpl(dashboardUserSearch));
        var properties = mock(ApplicationProperties.class);
        when(properties.dashboardUserPage()).thenReturn(5);
        var controller = new DashboardUserListApiController(properties, null, dashboardUserListApiService);

        var body = assertSecondPage(controller.list(new DashboardUserListApiRequest(), 1),
                "dashboard_user");

        var dashboardUserResponse = body.getDashboardUserResponseList().getFirst();
        assertEquals(42L, dashboardUserResponse.getSeqUserId());
        assertEquals("0", dashboardUserResponse.getDeleteFlag());
        assertEquals("1", dashboardUserResponse.getHeaderFlag());
        assertEquals("0", dashboardUserResponse.getFooterFlag());
        assertEquals("1", dashboardUserResponse.getMaskFlag());
        assertEquals("0", dashboardUserResponse.getEnclosureCharFlag());
        var selection = ArgumentCaptor.forClass(SelectOption.class);
        verify(dashboardUserSearch).findAll(selection.capture());
        assertSelection(selection.getValue(), "SEQ_USER_ID DESC");
    }

    /**
     * 健康情報のBMI区分と説明を一覧へ反映する。
     */
    @Test
    void listsHealthInfoWithBmiClassification() {
        HealthInfoSearchService search = mock(HealthInfoSearchService.class);
        CompositeHealthInfo healthy = new CompositeHealthInfo(21L, null, null, null, null, null, null, null,
                null, null, "11", null, null, null);
        CompositeHealthInfo unknown = new CompositeHealthInfo(null, null, null, null, null, null, null, null,
                null, null, "99", null, null, null);
        when(search.findHealthInfoDetailList(any(SelectOption.class)))
                .thenReturn(List.of(healthy, unknown));
        when(search.countByHealthInfoIdAndSeqUserId(null, null)).thenReturn(12L);
        HealthInfoListApiService service = new HealthInfoListApiServiceImpl(new AdminHealthQueryServiceImpl(search));
        var properties = mock(ApplicationProperties.class);
        when(properties.healthinfoPage()).thenReturn(5);
        var controller = new HealthInfoListApiController(properties, null, service);

        var body = assertSecondPage(controller.list(new HealthInfoListApiRequest(), 1),
                "healthinfo");

        var item = body.getHealthInfoResponseList().getFirst();
        assertEquals(21L, item.getSeqHealthInfoId());
        assertEquals("11", item.getBmiStatus().getStatus());
        assertEquals("普通体重", item.getBmiStatus().getMessage());
        assertNull(body.getHealthInfoResponseList().get(1).getBmiStatus().getMessage());
        var selection = ArgumentCaptor.forClass(SelectOption.class);
        verify(search).findHealthInfoDetailList(selection.capture());
        assertSelection(selection.getValue(), "SEQ_HEALTH_INFO_ID DESC");
    }

    /**
     * 問い合わせ本文と種別、ステータスの表示名を一覧へ反映する。
     *
     * @throws BaseException
     *     問い合わせ本文の読み込みに失敗した場合
     */
    @Test
    void listsInquiriesWithBodyAndLabels() throws BaseException {
        InquiryManagementService component = mock(InquiryManagementService.class);
        CompositeInquiry inquiry = new CompositeInquiry(31L, 4L, 7L, "01", "対応中", "02", "質問", null, null,
                null, null);
        when(component.getInquiryList(any(SelectOption.class)))
                .thenReturn(List.of(inquiry));
        when(component.getInquiryBody(inquiry)).thenReturn("本文");
        when(component.count()).thenReturn(12L);
        InquiryListApiService service = new InquiryListApiServiceImpl(component);
        var properties = mock(ApplicationProperties.class);
        when(properties.inquiryPage()).thenReturn(5);
        var controller = new InquiryListApiController(properties, null, service);

        var body = assertSecondPage(controller.list(new InquiryListApiRequest(), 1),
                "inquiry");

        var item = body.getInquiryList().getFirst();
        assertEquals(31L, item.getSeqInquiryMngId());
        assertEquals(7L, item.getSeqLoginId());
        assertEquals("本文", item.getBody());
        assertEquals("01", item.getStatus().getValue());
        assertEquals("対応中", item.getStatus().getLabel());
        assertEquals("02", item.getType().getValue());
        assertEquals("質問", item.getType().getLabel());
        var selection = ArgumentCaptor.forClass(SelectOption.class);
        verify(component).getInquiryList(selection.capture());
        assertSelection(selection.getValue(), "REG_DATE ASC");
    }

    /**
     * 同じジョブインスタンスIDのパラメータ行を1件にまとめ、パラメータなしのジョブも残す。
     */
    @Test
    void groupsJobParametersByInstanceInQueryOrder() {
        BatchJobSearchService search = mock(BatchJobSearchService.class);
        LocalDateTime start = LocalDateTime.of(2026, 1, 2, 3, 4);
        var first = new CustomJobData(32L, start, null, "COMPLETED", "report", "date", "2026-01-02");
        when(search.findAll(any(SelectOption.class))).thenReturn(List.of(
                first, jobRow(32L, "format", "csv"), jobRow(20L, null, null)));
        when(search.count()).thenReturn(12L);
        JobListApiService service = new JobListApiServiceImpl(search);
        var properties = mock(ApplicationProperties.class);
        when(properties.jobPage()).thenReturn(5);
        var controller = new JobListApiController(properties, null, service);

        var body = assertSecondPage(controller.list(new JobListApiRequest(), 1), "job");

        assertEquals(2, body.getJobList().size());
        var item = body.getJobList().getFirst();
        assertEquals(32L, item.getJobInstanceId());
        assertEquals("report", item.getJobName());
        assertEquals(start, item.getStartTime());
        assertEquals("COMPLETED", item.getStatus());
        assertEquals(2, item.getParameterList().size());
        assertEquals("date", item.getParameterList().getFirst().getName());
        assertEquals("csv", item.getParameterList().getLast().getValue());
        assertEquals(20L, body.getJobList().getLast().getJobInstanceId());
        assertNull(body.getJobList().getLast().getParameterList());
        var selection = ArgumentCaptor.forClass(SelectOption.class);
        verify(search).findAll(selection.capture());
        assertEquals(5L, selection.getValue().getPageable().getOffset());
    }

    /** 同じインスタンスの先頭の実行に引数がない場合も、後続実行の引数を表示する。 */
    @Test
    void collectsParametersFromLaterExecutions() {
        var search = mock(BatchJobSearchService.class);
        var first = new CustomJobData(32L, null, null, "FAILED", null, null, null);
        when(search.findAll(any(SelectOption.class))).thenReturn(List.of(first, jobRow(32L, "format", "csv")));
        var jobs = new JobListApiServiceImpl(search).getJobList(PageRequest.of(0, 2));
        assertEquals(1, jobs.size());
        assertEquals("FAILED", jobs.getFirst().getStatus());
        assertEquals("csv", jobs.getFirst().getParameterList().getFirst().getValue());
    }

    /**
     * お知らせのDB情報と本文・タグを一つの一覧要素に組み立てる。
     *
     * @throws BaseException
     *     お知らせ本文の読み込みに失敗した場合
     */
    @Test
    void listsNewsWithStoredBodyAndTag() throws BaseException {
        NewsPublicationService component = mock(NewsPublicationService.class);
        NewsInfo entity = new NewsInfo();
        entity.setSeqNewsInfoId(22L);
        entity.setS3Key("news/sample");
        NewsDto dto = new NewsDto();
        dto.setTitle("お知らせ");
        dto.setDate("2026/01/02");
        dto.setDetail("本文");
        NewsDto.Tag tag = new NewsDto.Tag();
        tag.setColor("blue");
        tag.setName("運用");
        dto.setTag(tag);
        when(component.findAll(any(SelectOption.class))).thenReturn(List.of(entity));
        when(component.getNewsDto("news/sample")).thenReturn(dto);
        when(component.count()).thenReturn(12L);
        NewsListApiService service = instantiateClass(getResolvableConstructor(NewsListApiServiceImpl.class),
                component);
        var properties = mock(ApplicationProperties.class);
        when(properties.newsPage()).thenReturn(5);
        var controller = instantiateClass(
                getResolvableConstructor(NewsListApiController.class),
                        properties, null, service);

        var body = assertSecondPage(controller.index(new NewsListApiRequest(), 1),
                "news");

        var item = body.getNewsList().getFirst();
        assertEquals(22L, item.getSeqNewsInfoId());
        assertEquals("お知らせ", item.getTitle());
        assertEquals("本文", item.getDetail());
        assertEquals("2026/01/02", item.getDate());
        assertEquals("blue", item.getTag().getColor());
        assertEquals("運用", item.getTag().getName());
        var selection = ArgumentCaptor.forClass(SelectOption.class);
        verify(component).findAll(selection.capture());
        assertSelection(selection.getValue(), "SEQ_NEWS_INFO_ID DESC");
    }

    /**
     * 通信ログの変換処理を含む一覧APIのテスト環境を作成する。
     *
     * @param search
     *     通信ログ検索サービス
     * @return 一覧APIに要求を送るMockMvc
     */
    private MockMvc apiLogMvc(ApiLogSearchService search) {
        var properties = mock(ApplicationProperties.class);
        when(properties.apiPage()).thenReturn(30);
        return MockMvcBuilders.standaloneSetup(new ApiLogListApiController(properties,
                mock(SlackApiComponent.class), new ApiLogListApiServiceImpl(search))).build();
    }

    /**
     * ジョブとパラメータを結合した検索結果の1行を作る。
     *
     * @param jobId
     *     ジョブ実行ID
     * @param name
     *     パラメータ名
     * @param value
     *     パラメータ値
     * @return 検索結果の1行
     */
    private CustomJobData jobRow(long jobId, String name, String value) {
        CustomJobData row = new CustomJobData(jobId, null, null, null, null, name, value);
        return row;
    }

    /**
     * 2ページ目に同じ抽出位置と各一覧のソート順を使うことを確認する。
     *
     * @param selection
     *     検索サービスに渡された抽出条件
     * @param sortOrder
     *     一覧に指定するソート順
     */
    private void assertSelection(SelectOption selection, String sortOrder) {
        assertEquals(sortOrder, selection.getOrderBy());
        assertEquals(5L, selection.getPageable().getOffset());
    }

    /**
     * 一覧レスポンスの成功結果と2ページ目のメタデータを確認する。
     *
     * @param <T>
     *     一覧レスポンスの型
     * @param response
     *     コントローラーのレスポンス
     * @param path
     *     ページングリンクに使う一覧パス
     * @return 検証したレスポンス本文
     */
    private <T extends BaseRootApiResponse> T assertSecondPage(ResponseEntity<T> response,
            String path) {
        assertEquals(HttpStatus.OK, response.getStatusCode());
        T body = response.getBody();
        assertNotNull(body);
        assertEquals(RootApiResult.SUCCESS, body.getRootApiResult());
        assertEquals(12L, body.getPaging().getTotalRecordNum());
        assertEquals(3L, body.getPaging().getTotalPage());
        assertEquals(1, body.getPaging().getCurrentPageNum());
        assertEquals(5, body.getPaging().getRecordPerPage());
        assertEquals(path + "?page=2", body.getPaging().getNextHref());
        return body;
    }
}
