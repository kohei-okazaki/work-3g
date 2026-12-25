package jp.co.ha.root.contents;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.beans.BeanUtils.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.db.crud.HealthInfoSearchService;
import jp.co.ha.business.db.crud.RootRoleMtSearchService;
import jp.co.ha.business.db.crud.DashboardUserInfoSearchService;
import jp.co.ha.business.tools.service.InquiryStatusMtSearchService;
import jp.co.ha.business.tools.service.impl.RoleCatalogServiceImpl;
import jp.co.ha.business.top.service.OperationOverviewService;
import jp.co.ha.business.top.service.impl.RegistrationSummaryServiceImpl;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.dto.CompositeMonthlyRegData;
import jp.co.ha.db.entity.InquiryStatusMt;
import jp.co.ha.db.entity.RootRoleMt;
import jp.co.ha.root.contents.dashboarduser.response.DashboardUserListApiResponse;
import jp.co.ha.root.contents.tools.controller.InquiryStatusMtListApiController;
import jp.co.ha.root.contents.tools.controller.RoleMtListApiController;
import jp.co.ha.root.contents.tools.request.InquiryStatusMtListApiRequest;
import jp.co.ha.root.contents.tools.request.RoleMtListApiRequest;
import jp.co.ha.root.contents.tools.service.impl.InquiryStatusMtListApiServiceImpl;
import jp.co.ha.root.contents.tools.service.impl.RoleMtListApiServiceImpl;
import jp.co.ha.root.contents.top.controller.TopApiController;
import jp.co.ha.root.contents.top.request.TopApiRequest;
import jp.co.ha.root.contents.top.response.TopApiResponse;
import jp.co.ha.root.contents.top.service.impl.TopApiServiceImpl;
import jp.co.ha.root.type.RootApiResult;

import tools.jackson.databind.json.JsonMapper;

/**
 * 管理者APIのグラフ集計、ロールと問い合わせステータスの結果を検証する。
 *
 * @version 1.0.0
 */
public class RootReadApiTest {

    /**
     * うるう日の件数を健康情報だけのグラフとして返す。
     *
     * @throws Exception
     *     HTTP要求の実行に失敗した場合
     */
    @Test
    void returnsOnlyHealthCountsThroughLeapDay() throws Exception {
        var dashboardUserSearch = mock(DashboardUserInfoSearchService.class);
        var health = mock(HealthInfoSearchService.class);
        when(health.findMonthly(LocalDateTime.of(2024, 2, 1, 0, 0),
                LocalDateTime.of(2024, 2, 29, 23, 59, 59)))
                        .thenReturn(List.of(dayCount(29, 7)));
        var mvc = MockMvcBuilders
                .standaloneSetup(instantiateClass(getResolvableConstructor(TopApiController.class),
                        null, null, new TopApiServiceImpl(
                                new RegistrationSummaryServiceImpl(dashboardUserSearch, health),
                                mock(OperationOverviewService.class)))).build();

        mvc.perform(get("/api/root/top/healthinfo").param("date", "202402"))
                .andExpect(status().isOk())
                .andExpect(content().json(
                        """
                                {"result":"0","health_info_reg_graph_list":[{"date":"2024/02/29","count":7}]}
                                """,
                        JsonCompareMode.STRICT));
        verifyNoInteractions(dashboardUserSearch);
    }

    /**
     * 月を指定しない場合の検索期間と空のグラフを確認する。
     *
     * @param date
     *     省略または空の年月
     * @throws Exception
     *     HTTP要求の実行に失敗した場合
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    void defaultsToCurrentMonth(String date) throws Exception {
        var dashboardUserSearch = mock(DashboardUserInfoSearchService.class);
        var health = mock(HealthInfoSearchService.class);
        var mvc = MockMvcBuilders
                .standaloneSetup(instantiateClass(getResolvableConstructor(TopApiController.class),
                        null, null, new TopApiServiceImpl(
                                new RegistrationSummaryServiceImpl(dashboardUserSearch, health),
                                mock(OperationOverviewService.class)))).build();
        var request = get("/api/root/top");
        if (date != null) {
            request.param("date", date);
        }
        try (var clock = mockStatic(DateTimeUtil.class, CALLS_REAL_METHODS)) {
            clock.when(DateTimeUtil::getSysDate)
                    .thenReturn(LocalDateTime.of(2025, 12, 31, 12, 0));
            mvc.perform(request).andExpect(status().isOk())
                    .andExpect(content().json(
                            """
                                    {"result":"0","user_reg_graph_list":[],"health_info_reg_graph_list":[]}
                                    """,
                            JsonCompareMode.STRICT));
        }
        var from = LocalDateTime.of(2025, 12, 1, 0, 0);
        var to = LocalDateTime.of(2025, 12, 31, 23, 59, 59);
        verify(dashboardUserSearch).findMonthly(from, to);
        verify(health).findMonthly(from, to);
    }

    /**
     * 不正な年月は集計前に拒否する。
     *
     * @param path
     *     集計対象のパス
     * @param date
     *     範囲外または桁不足の年月
     * @throws Exception
     *     HTTP要求の実行に失敗した場合
     */
    @ParameterizedTest
    @CsvSource({ "top,202400", "top/dashboard_user,202413", "top/healthinfo,20241" })
    void rejectsInvalidMonth(String path, String date) throws Exception {
        var dashboardUserSearch = mock(DashboardUserInfoSearchService.class);
        var health = mock(HealthInfoSearchService.class);
        var slack = mock(SlackApiComponent.class);
        var mvc = MockMvcBuilders
                .standaloneSetup(instantiateClass(getResolvableConstructor(TopApiController.class),
                        null, slack, new TopApiServiceImpl(
                                new RegistrationSummaryServiceImpl(dashboardUserSearch, health),
                                mock(OperationOverviewService.class))))
                .build();

        mvc.perform(get("/api/root/" + path).param("date", date))
                .andExpect(status().isBadRequest())
                .andExpect(content().json(
                        """
                                {"result":"1","errors":[{"message":"date format error. date is yyyymm"}]}
                                """,
                        JsonCompareMode.STRICT));
        verifyNoInteractions(dashboardUserSearch, health);
        verify(slack).sendError(eq(ContentType.ROOT), any(DateTimeException.class));
    }

    /**
     * うるう年2月の全日を検索し、登録数を対応するグラフへ割り当てる。
     */
    @Test
    void buildsBothRegistrationGraphsForLeapMonth() {
        DashboardUserInfoSearchService dashboardUserSearch = mock(DashboardUserInfoSearchService.class);
        HealthInfoSearchService healthInfo = mock(HealthInfoSearchService.class);
        LocalDateTime from = LocalDateTime.of(2024, 2, 1, 0, 0);
        LocalDateTime to = LocalDateTime.of(2024, 2, 29, 23, 59, 59);
        when(dashboardUserSearch.findMonthly(from, to)).thenReturn(List.of(dayCount(1, 3)));
        when(healthInfo.findMonthly(from, to)).thenReturn(List.of(dayCount(29, 7)));
        TopApiController controller =
                instantiateClass(getResolvableConstructor(TopApiController.class),
                        null, null, new TopApiServiceImpl(
                                new RegistrationSummaryServiceImpl(dashboardUserSearch, healthInfo),
                                mock(OperationOverviewService.class)));

        var response = controller.top(new TopApiRequest(), "202402");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        var body = response.getBody();
        assertEquals(RootApiResult.SUCCESS, body.getRootApiResult());
        assertEquals(3, body.getDashboardUserRegGraphList().getFirst().getCount());
        assertEquals(LocalDate.of(2024, 2, 1),
                body.getDashboardUserRegGraphList().getFirst().getDate());
        assertEquals(7, body.getHealthInfoRegGraphList().getFirst().getCount());
        assertEquals(LocalDate.of(2024, 2, 29),
                body.getHealthInfoRegGraphList().getFirst().getDate());
        verify(dashboardUserSearch).findMonthly(from, to);
        verify(healthInfo).findMonthly(from, to);
    }

    /**
     * 個別グラフのAPIでは利用者登録数のみを検索する。
     */
    @Test
    void fetchesOnlyDashboardUserRegistrationMetrics() {
        DashboardUserInfoSearchService dashboardUserSearch = mock(DashboardUserInfoSearchService.class);
        HealthInfoSearchService healthInfo = mock(HealthInfoSearchService.class);
        LocalDateTime from = LocalDateTime.of(2024, 2, 1, 0, 0);
        LocalDateTime to = LocalDateTime.of(2024, 2, 29, 23, 59, 59);
        when(dashboardUserSearch.findMonthly(from, to)).thenReturn(List.of(dayCount(1, 3)));
        TopApiController controller =
                instantiateClass(getResolvableConstructor(TopApiController.class),
                        null, null, new TopApiServiceImpl(
                                new RegistrationSummaryServiceImpl(dashboardUserSearch, healthInfo),
                                mock(OperationOverviewService.class)));

        var body = controller.dashboardUserRegistrations(new TopApiRequest(), "202402").getBody();

        assertEquals(3, body.getDashboardUserRegGraphList().getFirst().getCount());
        assertNull(body.getHealthInfoRegGraphList());
        verifyNoInteractions(healthInfo);
    }

    /**
     * 存在しない年月はエラーとして通知し、集計を起動しない。
     */
    @Test
    void rejectsInvalidMonthWithoutQuerying() {
        HealthInfoSearchService healthInfo = mock(HealthInfoSearchService.class);
        SlackApiComponent slack = mock(SlackApiComponent.class);
        TopApiController controller =
                instantiateClass(getResolvableConstructor(TopApiController.class),
                        null, slack, new TopApiServiceImpl(
                                new RegistrationSummaryServiceImpl(null, healthInfo),
                                mock(OperationOverviewService.class)));

        var response = controller.healthinfo(new TopApiRequest(), "202413");

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(RootApiResult.FAILURE, response.getBody().getRootApiResult());
        assertEquals("date format error. date is yyyymm",
                response.getBody().getErrorList().getFirst().getMessage());
        verify(slack).sendError(eq(ContentType.ROOT), any(DateTimeException.class));
        verifyNoInteractions(healthInfo);
    }

    /**
     * ロールマスタの値と表示名を選択肢として返す。
     */
    @Test
    void exposesRoleCodesAndLabels() {
        RootRoleMtSearchService search = mock(RootRoleMtSearchService.class);
        RootRoleMt entity = new RootRoleMt();
        entity.setRole("01");
        entity.setRoleName("閲覧");
        when(search.findAll()).thenReturn(List.of(entity));
        RoleMtListApiController controller =
                new RoleMtListApiController(null, null, new RoleMtListApiServiceImpl(
                        new RoleCatalogServiceImpl(search)));

        var response = controller.get(new RoleMtListApiRequest());

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(RootApiResult.SUCCESS, response.getBody().getRootApiResult());
        var item = response.getBody().getRoles().getFirst();
        assertEquals("01", item.getValue());
        assertEquals("閲覧", item.getLabel());
    }

    /**
     * 問い合わせステータスをコード順で取得し表示名とともに返す。
     */
    @Test
    void exposesStatusOptionsInCodeOrder() {
        InquiryStatusMtSearchService search = mock(InquiryStatusMtSearchService.class);
        InquiryStatusMt entity = new InquiryStatusMt();
        entity.setInquiryStatus("01");
        entity.setName("対応中");
        when(search.findAll(any(SelectOption.class))).thenReturn(List.of(entity));
        InquiryStatusMtListApiController controller =
                new InquiryStatusMtListApiController(null, null, new InquiryStatusMtListApiServiceImpl(search));

        var response = controller.get(new InquiryStatusMtListApiRequest());

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(RootApiResult.SUCCESS, response.getBody().getRootApiResult());
        var item = response.getBody().getStatuses().getFirst();
        assertEquals("01", item.getValue());
        assertEquals("対応中", item.getLabel());
        var selection = ArgumentCaptor.forClass(SelectOption.class);
        verify(search).findAll(selection.capture());
        assertEquals("INQUIRY_STATUS ASC", selection.getValue().getOrderBy());
    }

    /** 一般利用者一覧と登録件数の公開キーを読み書きしても内部名が外部に出ないことを確認する。 */
    @Test
    void roundTripsDashboardUserListsWithPublishedKeys() {
        var mapper = JsonMapper.builder().build();
        var dashboardUserListResponse = mapper.readValue("{\"user_list\":[]}", DashboardUserListApiResponse.class);
        var top = mapper.readValue("{\"user_reg_graph_list\":[]}", TopApiResponse.class);
        assertEquals(List.of(), dashboardUserListResponse.getDashboardUserResponseList());
        assertEquals(List.of(), top.getDashboardUserRegGraphList());
        var dashboardUserJson = mapper.readTree(mapper.writeValueAsString(dashboardUserListResponse));
        var topJson = mapper.readTree(mapper.writeValueAsString(top));
        assertEquals(mapper.readTree("[]"), dashboardUserJson.get("user_list"));
        assertEquals(mapper.readTree("[]"), topJson.get("user_reg_graph_list"));
        assertFalse(dashboardUserJson.has("dashboardUserResponseList"));
        assertFalse(topJson.has("dashboardUserRegGraphList"));
    }

    /** 呼び出し側で一覧を変更しても組み立て済みの一般利用者応答が変わらないことを確認する。 */
    @Test
    void isolatesDashboardUserListsFromCallerChanges() {
        var dashboardUserListResponse = new DashboardUserListApiResponse();
        var dashboardUserResponses = new ArrayList<DashboardUserListApiResponse.DashboardUserResponse>();
        dashboardUserResponses.add(new DashboardUserListApiResponse.DashboardUserResponse());
        dashboardUserListResponse.setDashboardUserResponseList(dashboardUserResponses);
        dashboardUserResponses.clear();
        dashboardUserListResponse.getDashboardUserResponseList().clear();
        assertEquals(1, dashboardUserListResponse.getDashboardUserResponseList().size());
        var mapper = JsonMapper.builder().build();
        var row = mapper.readTree(mapper.writeValueAsString(dashboardUserListResponse)).get("user_list").get(0);
        assertFalse(row.has("api_key"));
        assertFalse(row.has("key_digest"));
        dashboardUserListResponse.setDashboardUserResponseList(null);
        assertNull(dashboardUserListResponse.getDashboardUserResponseList());

        var top = new TopApiResponse();
        var dashboardUserCounts = new ArrayList<TopApiResponse.RegGraph>();
        dashboardUserCounts.add(new TopApiResponse.RegGraph());
        top.setDashboardUserRegGraphList(dashboardUserCounts);
        dashboardUserCounts.clear();
        top.getDashboardUserRegGraphList().clear();
        assertEquals(1, top.getDashboardUserRegGraphList().size());
        top.setDashboardUserRegGraphList(null);
        assertNull(top.getDashboardUserRegGraphList());
    }

    /**
     * うるう年2月の日次集計行を作る。
     *
     * @param day
     *     日付の日
     * @param count
     *     集計件数
     * @return 検索結果の集計行
     */
    private CompositeMonthlyRegData dayCount(int day, int count) {
        CompositeMonthlyRegData result = new CompositeMonthlyRegData(count, LocalDate.of(2024, 2, day));
        return result;
    }
}
