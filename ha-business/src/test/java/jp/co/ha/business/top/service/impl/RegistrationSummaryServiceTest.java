package jp.co.ha.business.top.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import jp.co.ha.business.dashboarduser.service.impl.DashboardUserListServiceImpl;
import jp.co.ha.business.db.crud.HealthInfoSearchService;
import jp.co.ha.business.db.crud.DashboardUserInfoSearchService;
import jp.co.ha.business.healthinfo.service.impl.AdminHealthQueryServiceImpl;

/**
 * 管理用の一覧と集計条件の回帰テスト。
 *
 * @version 1.0.0
 */
public class RegistrationSummaryServiceTest {

    /**
     * 管理者向け一覧の件数と指定期間をそれぞれ引き渡す。
     *
     * @throws Exception
     *     業務処理に失敗した場合
     */
    @Test
    void keepsPageTotalsAndSeparateTimePeriods() throws Exception {
        var dashboardUserInfoSearchService = mock(DashboardUserInfoSearchService.class);
        var records = mock(HealthInfoSearchService.class);
        var summary = new RegistrationSummaryServiceImpl(dashboardUserInfoSearchService, records);
        var from = LocalDate.of(2024, 2, 1).atStartOfDay();
        var to = from.plusMonths(1).minusSeconds(1);
        summary.dashboardUserRegistrations(from, to);
        summary.healthInfoRegistrations(from, to);
        verify(dashboardUserInfoSearchService).findMonthly(from, to);
        verify(records).findMonthly(from, to);
        var dashboardUserListService = new DashboardUserListServiceImpl(dashboardUserInfoSearchService);
        var health = new AdminHealthQueryServiceImpl(records);
        dashboardUserListService.findAll(null);
        health.findHealthInfoDetailList(null);
        when(dashboardUserInfoSearchService.countBySeqUserId(null)).thenReturn(4L);
        when(records.countByHealthInfoIdAndSeqUserId(null, null)).thenReturn(6L);
        assertEquals(4L, dashboardUserListService.count());
        assertEquals(6L, health.count());
        verify(dashboardUserInfoSearchService).findAll(null);
        verify(records).findHealthInfoDetailList(null);
    }

}
