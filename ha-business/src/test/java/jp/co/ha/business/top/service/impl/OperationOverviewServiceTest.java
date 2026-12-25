package jp.co.ha.business.top.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

import org.junit.jupiter.api.Test;

import jp.co.ha.business.db.crud.DashboardUserInfoSearchService;
import jp.co.ha.business.top.dto.OperationSummary;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.dto.CompositeMonthlyRegData;
import jp.co.ha.db.dto.RecentApiError;
import jp.co.ha.db.dto.RecentInquiry;
import jp.co.ha.db.dto.RecentJobExecution;
import jp.co.ha.db.mapper.ApiLogMapper;
import jp.co.ha.db.mapper.BatchJobExecutionMapper;
import jp.co.ha.db.mapper.HealthInfoMapper;
import jp.co.ha.db.mapper.InquiryManagementMapper;

/**
 * 運用概要の集計期間と各一覧の取得単位を検証する。
 *
 * @version 1.0.0
 */
public class OperationOverviewServiceTest {

    /** 一般利用者の有効件数を取得するサービス */
    private DashboardUserInfoSearchService dashboardUserInfoSearchService =
            mock(DashboardUserInfoSearchService.class);
    /** 健康情報の登録件数 */
    private HealthInfoMapper healthInfoMapper = mock(HealthInfoMapper.class);
    /** API 通信の集計と最新エラー */
    private ApiLogMapper apiLogMapper = mock(ApiLogMapper.class);
    /** ジョブ実行単位の照会 */
    private BatchJobExecutionMapper batchJobExecutionMapper = mock(BatchJobExecutionMapper.class);
    /** 問い合わせの概要 */
    private InquiryManagementMapper inquiryManagementMapper = mock(InquiryManagementMapper.class);
    /** 検証する業務サービス */
    private OperationOverviewServiceImpl operationOverviewService = new OperationOverviewServiceImpl(
            dashboardUserInfoSearchService, healthInfoMapper, apiLogMapper, batchJobExecutionMapper,
            inquiryManagementMapper);

    /**
     * 大晦日の終端でも各件数に同じ東京日付の半開区間を使い、利用者は全期間で集計する。
     */
    @Test
    void countsTodayFromOneTokyoTimestamp() {
        var from = LocalDateTime.of(2026, 12, 31, 0, 0);
        var until = LocalDateTime.of(2027, 1, 1, 0, 0);
        when(dashboardUserInfoSearchService.countBySeqUserId(null)).thenReturn(4000L);
        when(healthInfoMapper.countActiveRegisteredBetween(from, until)).thenReturn(30L);
        when(apiLogMapper.countActiveErrorsBetween(from, until)).thenReturn(2L);
        when(batchJobExecutionMapper.countFailedBetween(from, until)).thenReturn(1L);
        try (var clock = mockStatic(DateTimeUtil.class)) {
            clock.when(DateTimeUtil::getSysDate).thenReturn(until.minusNanos(1));
            assertEquals(new OperationSummary(4000, 30, 2, 1), operationOverviewService.summary());
            clock.verify(DateTimeUtil::getSysDate);
        }
        verifyNoInteractions(inquiryManagementMapper);
    }

    /**
     * 通信件数の対象月には、うるう日の終日を含めて翌月初を含めない。
     */
    @Test
    void countsDailyRequestsThroughLeapDay() {
        var month = YearMonth.of(2024, 2);
        var counts = List.of(new CompositeMonthlyRegData(14, month.atEndOfMonth()));
        when(apiLogMapper.selectDailyRequestCounts(
                LocalDateTime.of(2024, 2, 1, 0, 0), LocalDateTime.of(2024, 3, 1, 0, 0)))
                .thenReturn(counts);

        assertEquals(counts, operationOverviewService.apiRequests(month));
        verifyNoInteractions(dashboardUserInfoSearchService, healthInfoMapper,
                batchJobExecutionMapper, inquiryManagementMapper);
    }

    /**
     * 各概要を専用の検索だけで最大5件ずつ取得し、ジョブの再実行をまとめない。
     */
    @Test
    void fetchesFiveRowsPerListWithoutDetails() {
        var at = LocalDateTime.of(2026, 1, 1, 0, 0);
        var inquiries = List.of(new RecentInquiry(2L, "テスト", "00", "未対応", at));
        var jobs = List.of(new RecentJobExecution("job", "STARTED", at, null),
                new RecentJobExecution("job", "FAILED", at.minusMinutes(1), at));
        var errors = List.of(new RecentApiError("api", "POST", 599, at));
        when(inquiryManagementMapper.findRecentActive(5)).thenReturn(inquiries);
        when(batchJobExecutionMapper.findRecentExecutions(5)).thenReturn(jobs);
        when(apiLogMapper.findRecentErrors(5)).thenReturn(errors);

        var recent = operationOverviewService.recent();

        assertEquals(inquiries, recent.inquiries());
        assertEquals(jobs, recent.jobs());
        assertEquals(errors, recent.apiErrors());
        verify(inquiryManagementMapper).findRecentActive(5);
        verify(batchJobExecutionMapper).findRecentExecutions(5);
        verify(apiLogMapper).findRecentErrors(5);
        verifyNoMoreInteractions(inquiryManagementMapper, batchJobExecutionMapper, apiLogMapper);
        verifyNoInteractions(dashboardUserInfoSearchService, healthInfoMapper);
    }
}
