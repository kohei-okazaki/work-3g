package jp.co.ha.root.contents;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import jp.co.ha.business.component.InquiryComponent;
import jp.co.ha.business.component.NewsComponent;
import jp.co.ha.business.db.crud.read.ApiLogSearchService;
import jp.co.ha.business.db.crud.read.BatchJobSearchService;
import jp.co.ha.business.db.crud.read.HealthInfoSearchService;
import jp.co.ha.business.db.crud.read.UserSearchService;
import jp.co.ha.business.dto.NewsDto;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.entity.ApiLog;
import jp.co.ha.db.entity.custom.CompositeHealthInfo;
import jp.co.ha.db.entity.custom.CompositeInquiry;
import jp.co.ha.db.entity.custom.CompositeUser;
import jp.co.ha.db.entity.custom.CustomJobData;
import jp.co.ha.db.entity.NewsInfo;
import jp.co.ha.root.base.BaseRootApiResponse;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.api.controller.ApiLogListApiController;
import jp.co.ha.root.contents.api.request.ApiLogListApiRequest;
import jp.co.ha.root.contents.api.service.ApiLogService;
import jp.co.ha.root.contents.api.service.ApiLogServiceImpl;
import jp.co.ha.root.contents.appuser.controller.AppUserListApiController;
import jp.co.ha.root.contents.appuser.request.AppUserListApiRequest;
import jp.co.ha.root.contents.appuser.service.AppUserService;
import jp.co.ha.root.contents.appuser.service.AppUserServiceImpl;
import jp.co.ha.root.contents.healthinfo.controller.HealthInfoListApiController;
import jp.co.ha.root.contents.healthinfo.request.HealthInfoListApiRequest;
import jp.co.ha.root.contents.healthinfo.service.HealthInfoService;
import jp.co.ha.root.contents.healthinfo.service.HealthInfoServiceImpl;
import jp.co.ha.root.contents.inquiry.controller.InquiryListApiController;
import jp.co.ha.root.contents.inquiry.request.InquiryListApiRequest;
import jp.co.ha.root.contents.inquiry.service.InquiryService;
import jp.co.ha.root.contents.inquiry.service.InquiryServiceImpl;
import jp.co.ha.root.contents.job.controller.JobListApiController;
import jp.co.ha.root.contents.job.request.JobListApiRequest;
import jp.co.ha.root.contents.job.service.JobService;
import jp.co.ha.root.contents.job.service.JobServiceImpl;
import jp.co.ha.root.contents.news.controller.NewsListApiController;
import jp.co.ha.root.contents.news.request.NewsListApiRequest;
import jp.co.ha.root.contents.news.service.NewsService;
import jp.co.ha.root.contents.news.service.NewsServiceImpl;
import jp.co.ha.root.type.RootApiResult;

/**
 * 管理者APIの一覧取得とサービスによる検索条件、項目変換、ページングを検証する。
 *
 * @version 1.0.0
 */
public class RootPagedApiTest {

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
        when(search.findAll(any(SelectOption.class))).thenReturn(List.of(log, pendingLog));
        when(search.countBySeqApiLogId(null)).thenReturn(12L);
        ApiLogService service = new ApiLogServiceImpl();
        ReflectionTestUtils.setField(service, "searchService", search);
        var controller = new ApiLogListApiController();
        ReflectionTestUtils.setField(controller, "apiLogService", service);
        var properties = new ApplicationProperties();
        properties.setApiPage(5);
        ReflectionTestUtils.setField(controller, "applicationProperties", properties);

        var body = assertSecondPage(controller.list(new ApiLogListApiRequest(), 1), "apidata");

        assertEquals(17L, body.getApiLogList().getFirst().getSeqApiLogId());
        assertEquals(HttpStatus.NOT_FOUND, body.getApiLogList().getFirst().getHttpStatus());
        assertNull(body.getApiLogList().get(1).getHttpStatus());
        var selection = ArgumentCaptor.forClass(SelectOption.class);
        verify(search).findAll(selection.capture());
        assertSelection(selection.getValue(), "SEQ_API_LOG_ID DESC");
    }

    /**
     * 利用者の真偽値をAPIのフラグ値へ変換する。
     */
    @Test
    void listsAppUsersWithWireFlagValues() {
        UserSearchService search = mock(UserSearchService.class);
        CompositeUser user = new CompositeUser();
        user.setSeqUserId(42L);
        user.setDeleteFlag(false);
        user.setHeaderFlag(true);
        user.setFooterFlag(false);
        user.setMaskFlag(true);
        user.setEnclosureCharFlag(false);
        when(search.findAll(any(SelectOption.class))).thenReturn(List.of(user));
        when(search.countBySeqUserId(null)).thenReturn(12L);
        AppUserService service = new AppUserServiceImpl();
        ReflectionTestUtils.setField(service, "service", search);
        var controller = new AppUserListApiController();
        ReflectionTestUtils.setField(controller, "service", service);
        var properties = new ApplicationProperties();
        properties.setAccountPage(5);
        ReflectionTestUtils.setField(controller, "applicationProperties", properties);

        var body = assertSecondPage(controller.list(new AppUserListApiRequest(), 1), "account");

        var item = body.getAccountResponseList().getFirst();
        assertEquals(42L, item.getSeqUserId());
        assertEquals("0", item.getDeleteFlag());
        assertEquals("1", item.getHeaderFlag());
        assertEquals("0", item.getFooterFlag());
        assertEquals("1", item.getMaskFlag());
        assertEquals("0", item.getEnclosureCharFlag());
        var selection = ArgumentCaptor.forClass(SelectOption.class);
        verify(search).findAll(selection.capture());
        assertSelection(selection.getValue(), "SEQ_USER_ID DESC");
    }

    /**
     * 健康情報のBMI区分と説明を一覧へ反映する。
     */
    @Test
    void listsHealthInfoWithBmiClassification() {
        HealthInfoSearchService search = mock(HealthInfoSearchService.class);
        CompositeHealthInfo healthy = new CompositeHealthInfo();
        healthy.setSeqHealthInfoId(21L);
        healthy.setOverWeightStatus("11");
        CompositeHealthInfo unknown = new CompositeHealthInfo();
        unknown.setOverWeightStatus("99");
        when(search.findHealthInfoDetailList(any(SelectOption.class)))
                .thenReturn(List.of(healthy, unknown));
        when(search.countByHealthInfoIdAndSeqUserId(null, null)).thenReturn(12L);
        HealthInfoService service = new HealthInfoServiceImpl();
        ReflectionTestUtils.setField(service, "healthInfoSearchService", search);
        var controller = new HealthInfoListApiController();
        ReflectionTestUtils.setField(controller, "service", service);
        var properties = new ApplicationProperties();
        properties.setHealthinfoPage(5);
        ReflectionTestUtils.setField(controller, "applicationProperties", properties);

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
        InquiryComponent component = mock(InquiryComponent.class);
        CompositeInquiry inquiry = new CompositeInquiry();
        inquiry.setSeqInquiryMngId(31L);
        inquiry.setSeqUserId(4L);
        inquiry.setResponderLoginId(7L);
        inquiry.setInquiryStatus("01");
        inquiry.setInquiryStatusName("対応中");
        inquiry.setInquiryType("02");
        inquiry.setInquiryTypeName("質問");
        when(component.getInquiryList(any(SelectOption.class))).thenReturn(List.of(inquiry));
        when(component.getInquiryBody(inquiry)).thenReturn("本文");
        when(component.count()).thenReturn(12L);
        InquiryService service = new InquiryServiceImpl();
        ReflectionTestUtils.setField(service, "component", component);
        var controller = new InquiryListApiController();
        ReflectionTestUtils.setField(controller, "service", service);
        var properties = new ApplicationProperties();
        properties.setInquiryPage(5);
        ReflectionTestUtils.setField(controller, "applicationProperties", properties);

        var body = assertSecondPage(controller.list(new InquiryListApiRequest(), 1), "inquiry");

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
     * 同じジョブ実行IDのパラメータ行を1件にまとめ、パラメータなしのジョブも残す。
     */
    @Test
    void groupsJobParametersByInstanceInQueryOrder() {
        BatchJobSearchService search = mock(BatchJobSearchService.class);
        LocalDateTime start = LocalDateTime.of(2026, 1, 2, 3, 4);
        CustomJobData first = jobRow(32L, "date", "2026-01-02");
        first.setJobName("report");
        first.setStartTime(start);
        first.setStatus("COMPLETED");
        when(search.findAll(any(SelectOption.class))).thenReturn(List.of(
                first, jobRow(32L, "format", "csv"), jobRow(20L, null, null)));
        when(search.count()).thenReturn(12L);
        JobService service = new JobServiceImpl();
        ReflectionTestUtils.setField(service, "searchService", search);
        var controller = new JobListApiController();
        ReflectionTestUtils.setField(controller, "jobService", service);
        var properties = new ApplicationProperties();
        properties.setJobPage(5);
        ReflectionTestUtils.setField(controller, "applicationProperties", properties);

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

    /**
     * お知らせのDB情報と本文・タグを一つの一覧要素に組み立てる。
     *
     * @throws BaseException
     *     お知らせ本文の読み込みに失敗した場合
     */
    @Test
    void listsNewsWithStoredBodyAndTag() throws BaseException {
        NewsComponent component = mock(NewsComponent.class);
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
        NewsService service = new NewsServiceImpl();
        ReflectionTestUtils.setField(service, "component", component);
        var controller = new NewsListApiController();
        ReflectionTestUtils.setField(controller, "service", service);
        var properties = new ApplicationProperties();
        properties.setNewsPage(5);
        ReflectionTestUtils.setField(controller, "applicationProperties", properties);

        var body = assertSecondPage(controller.index(new NewsListApiRequest(), 1), "news");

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
        CustomJobData row = new CustomJobData();
        row.setJobInstanceId(jobId);
        row.setParameterName(name);
        row.setParameterValue(value);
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
