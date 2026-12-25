package jp.co.ha.root.contents.top.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.top.dto.OperationSummary;
import jp.co.ha.business.top.dto.RecentOperations;
import jp.co.ha.business.top.service.OperationOverviewService;
import jp.co.ha.business.top.service.RegistrationSummaryService;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.dto.CompositeMonthlyRegData;
import jp.co.ha.db.dto.RecentApiError;
import jp.co.ha.db.dto.RecentInquiry;
import jp.co.ha.db.dto.RecentJobExecution;
import jp.co.ha.root.contents.top.request.TopApiRequest;
import jp.co.ha.root.contents.top.service.impl.TopApiServiceImpl;

/**
 * 運用概要の項目、日時、未取得項目の除外、年月エラーを検証する。
 *
 * @version 1.0.0
 */
public class TopApiControllerTest {

    /** 登録数のグラフ集計 */
    private RegistrationSummaryService registrationSummaryService = mock(RegistrationSummaryService.class);
    /** 運用概要の集計 */
    private OperationOverviewService operationOverviewService = mock(OperationOverviewService.class);
    /** 実際の応答編集を使用する運用概要 API */
    private TopApiController controller = new TopApiController(null, mock(SlackApiComponent.class),
            new TopApiServiceImpl(registrationSummaryService, operationOverviewService));
    /** JSON の形式と HTTP ステータスを検証するクライアント */
    private MockMvc mvc = MockMvcBuilders.standaloneSetup(controller).build();

    /**
     * 件数は数値で返し、別の API で取得する未対応件数やグラフは含めない。
     *
     * @throws Exception
     *     HTTP 要求の実行に失敗した場合
     */
    @Test
    void exposesOnlyTheFourSummaryCounts() throws Exception {
        when(operationOverviewService.summary()).thenReturn(new OperationSummary(3456, 27, 0, 1));

        mvc.perform(get("/api/root/top/summary")).andExpect(status().isOk())
                .andExpect(content().json("""
                        {"result":"0","dashboard_user_count":3456,"health_info_count":27,
                         "api_error_count":0,"failed_job_count":1}
                        """, JsonCompareMode.STRICT));
        verify(operationOverviewService).summary();
        verifyNoMoreInteractions(operationOverviewService);
        verifyNoInteractions(registrationSummaryService);
    }

    /**
     * 指標の集計失敗はゼロ件で返さず、共通エラーに変換する。
     *
     * @throws Exception
     *     HTTP 要求の実行に失敗した場合
     */
    @Test
    void reportsFailedSummaryInsteadOfZeros() throws Exception {
        when(operationOverviewService.summary()).thenThrow(new IllegalStateException());

        mvc.perform(get("/api/root/top/summary")).andExpect(status().isInternalServerError())
                .andExpect(content().json("""
                        {"result":"1","errors":[{"message":"unexpected error."}]}
                        """, JsonCompareMode.STRICT));
    }

    /**
     * 年越し前の省略値は東京時刻の12月として扱い、対象なしは空配列を返す。
     *
     * @param date
     *     省略、空文字または空白の年月指定
     * @throws Exception
     *     HTTP 要求の実行に失敗した場合
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "  ")
    void defaultsToCurrentMonth(String date) throws Exception {
        var request = get("/api/root/top/apidata");
        if (date != null) {
            request.param("date", date);
        }
        try (var clock = mockStatic(DateTimeUtil.class, CALLS_REAL_METHODS)) {
            clock.when(DateTimeUtil::getSysDate).thenReturn(LocalDateTime.of(2025, 12, 31, 23, 59));
            mvc.perform(request).andExpect(status().isOk())
                    .andExpect(content().json("""
                            {"result":"0","api_log_graph_list":[]}
                            """, JsonCompareMode.STRICT));
        }
        verify(operationOverviewService).apiRequests(YearMonth.of(2025, 12));
        verifyNoInteractions(registrationSummaryService);
    }

    /**
     * 指定した月の API 通信だけを集計し既存グラフと同じ日付形式で返す。
     *
     * @throws Exception
     *     HTTP 要求の実行に失敗した場合
     */
    @Test
    void fetchesOnlyApiRequestGraph() throws Exception {
        var february = YearMonth.of(2024, 2);
        when(operationOverviewService.apiRequests(february))
                .thenReturn(List.of(new CompositeMonthlyRegData(105, february.atEndOfMonth())));

        mvc.perform(get("/api/root/top/apidata").param("date", "202402")).andExpect(status().isOk())
                .andExpect(content().json("""
                        {"result":"0","api_log_graph_list":[{"date":"2024/02/29","count":105}]}
                        """, JsonCompareMode.STRICT));
        verify(operationOverviewService).apiRequests(february);
        verifyNoMoreInteractions(operationOverviewService);
        verifyNoInteractions(registrationSummaryService);
    }

    /**
     * 不正な年月は集計前に拒否する。
     *
     * @param date
     *     形式不正または存在しない年月
     * @throws Exception
     *     HTTP 要求の実行に失敗した場合
     */
    @ParameterizedTest
    @ValueSource(strings = { "20241", "202413", "202400", "202401 ", " 202401", "2024/01", "+1234501" })
    void rejectsInvalidMonth(String date) throws Exception {
        mvc.perform(get("/api/root/top/apidata").param("date", date))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"result":"1","errors":[{"message":"date format error. date is yyyymm"}]}
                        """, JsonCompareMode.STRICT));
        verifyNoInteractions(registrationSummaryService, operationOverviewService);
    }

    /**
     * 最新一覧は概要だけとし、未知の HTTP ステータス、未確定日時、名称の欠損を維持する。
     *
     * @throws Exception
     *     HTTP 要求の実行に失敗した場合
     */
    @Test
    void exposesOnlyRecentFields() throws Exception {
        var date = LocalDateTime.of(2026, 1, 1, 8, 5, 3);
        when(operationOverviewService.recent()).thenReturn(new RecentOperations(
                List.of(new RecentInquiry(3L, "テスト", "00", "未対応", date),
                        new RecentInquiry(2L, "確認", "99", null, date)),
                List.of(new RecentJobExecution("job", "STARTED", date, null),
                        new RecentJobExecution("job", null, null, null)),
                List.of(new RecentApiError("api", "POST", 599, date))));

        mvc.perform(get("/api/root/top/recent")).andExpect(status().isOk())
                .andExpect(content().json("""
                        {"result":"0","inquiry_list":[
                           {"seq_inquiry_mng_id":3,"title":"テスト","status":{"value":"00","label":"未対応"},
                            "reg_date":"2026/01/01 08:05:03"},
                           {"seq_inquiry_mng_id":2,"title":"確認","status":{"value":"99","label":null},
                            "reg_date":"2026/01/01 08:05:03"}],
                         "job_list":[
                           {"job_name":"job","status":"STARTED","start_time":"2026/01/01 08:05:03","end_time":null},
                           {"job_name":"job","status":null,"start_time":null,"end_time":null}],
                         "api_error_list":[{"api_name":"api","http_method":"POST","http_status":599,
                            "request_date":"2026/01/01 08:05:03"}]}
                        """, JsonCompareMode.STRICT));
        verify(operationOverviewService).recent();
        verifyNoMoreInteractions(operationOverviewService);
        verifyNoInteractions(registrationSummaryService);
        assertFalse(controller.recent(new TopApiRequest()).getBody().toString().contains("テスト"));
    }

    /**
     * 対象なしは各項目を空配列で返す。
     *
     * @throws Exception
     *     HTTP 要求の実行に失敗した場合
     */
    @Test
    void returnsEmptyLists() throws Exception {
        when(operationOverviewService.recent())
                .thenReturn(new RecentOperations(List.of(), List.of(), List.of()));

        mvc.perform(get("/api/root/top/recent")).andExpect(status().isOk())
                .andExpect(content().json("""
                        {"result":"0","inquiry_list":[],"job_list":[],"api_error_list":[]}
                        """, JsonCompareMode.STRICT));
    }
}
