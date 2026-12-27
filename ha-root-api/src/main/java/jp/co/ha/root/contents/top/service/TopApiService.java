package jp.co.ha.root.contents.top.service;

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

/**
 * グラフの年月を解釈し、運用概要の集計と履歴から表示項目だけを応答に設定する。
 *
 * @version 1.0.0
 */
@Service
public class TopApiService {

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
    public TopApiService(RegistrationSummaryService registrationSummaryService,
            OperationOverviewService operationOverviewService) {
        this.registrationSummaryService = registrationSummaryService;
        this.operationOverviewService = operationOverviewService;
    }

    /**
     * 指定された系列を月別のグラフに変換する。
     *
     * @param date
     *     集計年月。未指定の場合は当月
     * @param graph
     *     取得する系列
     * @param response
     *     グラフの設定先
     * @throws java.time.DateTimeException
     *     年月の形式が不正な場合
     */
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

    /**
     * 全期間の一般利用者数と当日の件数を設定する。
     *
     * @param response
     *     指標の設定先
     */
    public void populateSummary(TopApiResponse response) {
        var summary = operationOverviewService.summary();
        response.setSummary(summary.dashboardUserCount(), summary.healthInfoCount(),
                summary.apiErrorCount(), summary.failedJobCount());
    }

    /**
     * 最新の問い合わせ、ジョブ実行と API エラーの表示項目を設定する。
     *
     * @param response
     *     履歴の設定先
     */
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

    /**
     * 個別の月切替では対象の系列だけを取得するためのグラフ種別。
     *
     * @version 1.0.0
     */
    public enum Graph {
        /** 既存の初期取得で返す一般利用者と健康情報の両方の登録件数 */
        REGISTRATIONS,
        /** 一般利用者の登録件数 */
        DASHBOARD_USER,
        /** 健康情報の登録件数 */
        HEALTH_INFO,
        /** API 通信件数 */
        API_LOG
    }
}
