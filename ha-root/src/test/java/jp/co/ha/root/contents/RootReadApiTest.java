package jp.co.ha.root.contents;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.db.crud.read.HealthInfoSearchService;
import jp.co.ha.business.db.crud.read.InquiryStatusMtSearchService;
import jp.co.ha.business.db.crud.read.RootRoleMtSearchService;
import jp.co.ha.business.db.crud.read.UserSearchService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.db.entity.custom.CompositeMonthlyRegData;
import jp.co.ha.db.entity.InquiryStatusMt;
import jp.co.ha.db.entity.RootRoleMt;
import jp.co.ha.root.contents.healthcheck.controller.HealthCheckApiController;
import jp.co.ha.root.contents.tools.controller.InquiryStatusMtListApiController;
import jp.co.ha.root.contents.tools.controller.RoleMtListApiController;
import jp.co.ha.root.contents.tools.request.InquiryStatusMtListApiRequest;
import jp.co.ha.root.contents.tools.request.RoleMtListApiRequest;
import jp.co.ha.root.contents.top.controller.TopApiController;
import jp.co.ha.root.contents.top.request.TopApiRequest;
import jp.co.ha.root.type.RootApiResult;

/**
 * 管理者APIの疎通確認、グラフ集計、ロールと問い合わせステータスの結果を検証する。
 *
 * @version 1.0.0
 */
public class RootReadApiTest {

    /**
     * HTTPの疎通確認エンドポイントが成功コードをJSONで返すことを確認する。
     *
     * @throws Exception
     *     疎通確認リクエストの実行に失敗した場合
     */
    @Test
    void servesHealthCheckAtRootEndpoint() throws Exception {
        var mvc = MockMvcBuilders.standaloneSetup(new HealthCheckApiController()).build();

        mvc.perform(get("/api/root/healthcheck"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"result\":\"0\"}"));
    }

    /**
     * うるう年2月の全日を検索し、登録数を対応するグラフへ割り当てる。
     */
    @Test
    void buildsBothRegistrationGraphsForLeapMonth() {
        UserSearchService users = mock(UserSearchService.class);
        HealthInfoSearchService healthInfo = mock(HealthInfoSearchService.class);
        LocalDateTime from = LocalDateTime.of(2024, 2, 1, 0, 0);
        LocalDateTime to = LocalDateTime.of(2024, 2, 29, 23, 59, 59);
        when(users.findMonthly(from, to)).thenReturn(List.of(dayCount(1, 3)));
        when(healthInfo.findMonthly(from, to)).thenReturn(List.of(dayCount(29, 7)));
        TopApiController controller = new TopApiController();
        ReflectionTestUtils.setField(controller, "userSearchService", users);
        ReflectionTestUtils.setField(controller, "healthInfoSearchService", healthInfo);

        var response = controller.top(new TopApiRequest(), "202402");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        var body = response.getBody();
        assertEquals(RootApiResult.SUCCESS, body.getRootApiResult());
        assertEquals(3, body.getAccountRegGraphList().getFirst().getCount());
        assertEquals(LocalDate.of(2024, 2, 1),
                body.getAccountRegGraphList().getFirst().getDate());
        assertEquals(7, body.getHealthInfoRegGraphList().getFirst().getCount());
        assertEquals(LocalDate.of(2024, 2, 29),
                body.getHealthInfoRegGraphList().getFirst().getDate());
        verify(users).findMonthly(from, to);
        verify(healthInfo).findMonthly(from, to);
    }

    /**
     * 個別グラフのAPIでは利用者登録数のみを検索する。
     */
    @Test
    void fetchesOnlyAccountMetricsForAccountEndpoint() {
        UserSearchService users = mock(UserSearchService.class);
        HealthInfoSearchService healthInfo = mock(HealthInfoSearchService.class);
        LocalDateTime from = LocalDateTime.of(2024, 2, 1, 0, 0);
        LocalDateTime to = LocalDateTime.of(2024, 2, 29, 23, 59, 59);
        when(users.findMonthly(from, to)).thenReturn(List.of(dayCount(1, 3)));
        TopApiController controller = new TopApiController();
        ReflectionTestUtils.setField(controller, "userSearchService", users);
        ReflectionTestUtils.setField(controller, "healthInfoSearchService", healthInfo);

        var body = controller.account(new TopApiRequest(), "202402").getBody();

        assertEquals(3, body.getAccountRegGraphList().getFirst().getCount());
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
        TopApiController controller = new TopApiController();
        ReflectionTestUtils.setField(controller, "healthInfoSearchService", healthInfo);
        ReflectionTestUtils.setField(controller, "slack", slack);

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
        RoleMtListApiController controller = new RoleMtListApiController();
        ReflectionTestUtils.setField(controller, "rootRoleMtSearchService", search);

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
        InquiryStatusMtListApiController controller = new InquiryStatusMtListApiController();
        ReflectionTestUtils.setField(controller, "service", search);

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
        CompositeMonthlyRegData result = new CompositeMonthlyRegData();
        result.setDate(LocalDate.of(2024, 2, day));
        result.setCount(count);
        return result;
    }
}
