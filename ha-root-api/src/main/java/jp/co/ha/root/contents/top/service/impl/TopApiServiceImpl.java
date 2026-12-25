package jp.co.ha.root.contents.top.service.impl;

import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDD_NOSEP_STRICT;

import java.time.DateTimeException;
import java.time.YearMonth;
import java.util.List;

import org.springframework.stereotype.Service;

import jp.co.ha.business.top.service.OperationOverviewService;
import jp.co.ha.business.top.service.RegistrationSummaryService;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.common.util.StringUtil;
import jp.co.ha.db.dto.CompositeMonthlyRegData;
import jp.co.ha.root.contents.top.response.TopApiResponse;
import jp.co.ha.root.contents.top.response.TopApiResponse.ApiError;
import jp.co.ha.root.contents.top.response.TopApiResponse.Inquiry;
import jp.co.ha.root.contents.top.response.TopApiResponse.InquiryStatus;
import jp.co.ha.root.contents.top.response.TopApiResponse.Job;
import jp.co.ha.root.contents.top.response.TopApiResponse.RegGraph;
import jp.co.ha.root.contents.top.service.TopApiService;

/**
 * グラフの年月を解釈し、運用概要の集計と履歴から表示項目だけを応答に設定する。
 *
 * @version 1.0.0
 */
@Service
public class TopApiServiceImpl implements TopApiService {

    /** 登録件数の集計 */
    private final RegistrationSummaryService registrationSummaryService;
    /** 運用指標、通信推移と直近の履歴 */
    private final OperationOverviewService operationOverviewService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param registrationSummaryService
     *     登録件数の集計
     * @param operationOverviewService
     *     運用状況の照会
     */
    public TopApiServiceImpl(RegistrationSummaryService registrationSummaryService,
            OperationOverviewService operationOverviewService) {
        this.registrationSummaryService = registrationSummaryService;
        this.operationOverviewService = operationOverviewService;
    }

    @Override
    public void populate(String date, Graph graph, TopApiResponse response) {
        var month = targetMonth(date);
        if (graph == Graph.API_LOG) {
            response.setApiLogGraphList(graph(operationOverviewService.apiRequests(month)));
            return;
        }
        var from = month.atDay(1).atStartOfDay();
        var to = month.atEndOfMonth().atTime(23, 59, 59);
        if (graph == Graph.REGISTRATIONS || graph == Graph.DASHBOARD_USER) {
            var dashboardUserRegistrations = registrationSummaryService.dashboardUserRegistrations(from, to);
            response.setDashboardUserRegGraphList(graph(dashboardUserRegistrations));
        }
        if (graph == Graph.REGISTRATIONS || graph == Graph.HEALTH_INFO) {
            response.setHealthInfoRegGraphList(graph(registrationSummaryService.healthInfoRegistrations(from, to)));
        }
    }

    @Override
    public void populateSummary(TopApiResponse response) {
        var summary = operationOverviewService.summary();
        response.setSummary(summary.dashboardUserCount(), summary.healthInfoCount(),
                summary.apiErrorCount(), summary.failedJobCount());
    }

    @Override
    public void populateRecent(TopApiResponse response) {
        var recent = operationOverviewService.recent();
        var inquiries = recent.inquiries().stream()
                .map(row -> new Inquiry(row.seqInquiryMngId(), row.title(),
                        new InquiryStatus(row.inquiryStatusName(), row.inquiryStatus()), row.regDate()))
                .toList();
        var jobs = recent.jobs().stream()
                .map(row -> new Job(row.jobName(), row.status(), row.startTime(), row.endTime()))
                .toList();
        var errors = recent.apiErrors().stream()
                .map(row -> new ApiError(row.apiName(), row.httpMethod(), row.httpStatus(), row.requestDate()))
                .toList();
        response.setRecent(inquiries, jobs, errors);
    }

    /**
     * 月替わりでも範囲がずれないよう、1回の要求で対象月を一度だけ決定する。
     *
     * @param date
     *     画面で指定した年月
     * @return 指定月。未指定なら日本時間の当月
     * @throws DateTimeException
     *     年月の形式が不正な場合
     */
    private YearMonth targetMonth(String date) {
        if (StringUtil.isEmpty(date)) {
            return YearMonth.from(DateTimeUtil.getSysDate());
        }
        if (!date.matches("[0-9]{6}")) {
            throw new DateTimeException("Invalid year and month");
        }
        return YearMonth.from(DateTimeUtil.toLocalDate(date + "01", YYYYMMDD_NOSEP_STRICT));
    }

    /**
     * 月別件数をグラフ表示用に変換する。
     *
     * @param rows
     *     月別件数
     * @return グラフの系列
     */
    private List<RegGraph> graph(List<CompositeMonthlyRegData> rows) {
        return rows.stream().map(row -> {
            RegGraph graph = new RegGraph();
            BeanUtil.copy(row, graph);
            return graph;
        }).toList();
    }
}
