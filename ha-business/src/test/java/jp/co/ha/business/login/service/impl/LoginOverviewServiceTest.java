package jp.co.ha.business.login.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import jp.co.ha.business.db.crud.DashboardUserRecoverySearchService;
import jp.co.ha.business.db.crud.HealthInfoSearchService;
import jp.co.ha.business.db.crud.UserHealthGoalSelectService;
import jp.co.ha.business.healthinfo.service.impl.HealthInfoCalcServiceImpl;
import jp.co.ha.business.healthinfo.type.HealthInfoStatus;
import jp.co.ha.db.entity.UserHealthGoal;
import jp.co.ha.db.mapper.HealthInfoMapper;

/**
 * ログイン後の表示対象の回帰テスト。
 *
 * @version 1.0.0
 */
public class LoginOverviewServiceTest {

    /**
     * 前回との体重差の精度と再設定後のバージョンを維持する。
     *
     * @throws Exception
     *     業務処理に失敗した場合
     */
    @Test
    void keepsPrecisionAndChecksCurrentVersion() throws Exception {
        var search = mock(HealthInfoSearchService.class);
        var goals = mock(UserHealthGoalSelectService.class);
        var goal = new UserHealthGoal();
        when(goals.findEnableById(7L)).thenReturn(Optional.of(goal));
        var overview = new LoginOverviewServiceImpl(search, goals, new HealthInfoCalcServiceImpl(),
                mock(HealthInfoMapper.class));
        overview.latest(7L);
        overview.graph(7L);
        assertTrue(overview.needsNotice(7L));
        assertSame(goal, overview.goal(7L));
        verify(search, times(2)).findBySeqUserId(eq(7L), any());
        verify(search).findBySeqUserId(eq(7L), argThat(option -> option.getLimit() == 10
                && "HEALTH_INFO_REG_DATE DESC,SEQ_HEALTH_INFO_ID DESC".equals(option.getOrderBy())));
        assertEquals(new BigDecimal("-0.02"), overview.difference(
                new BigDecimal("60.00"), new BigDecimal("60.02")));
        assertEquals(HealthInfoStatus.EVEN, overview.status(BigDecimal.ONE, BigDecimal.ONE));
        var dashboardUserRecoverySearchService = mock(DashboardUserRecoverySearchService.class);
        when(dashboardUserRecoverySearchService.findLoginVersion(7L, "test", "member@example.test")).thenReturn(2L);
        when(dashboardUserRecoverySearchService.findCurrentVersion(7L)).thenReturn(3L);
        var versions = new DashboardLoginVersionServiceImpl(dashboardUserRecoverySearchService);
        assertNotEquals(versions.findLoginVersion(7L, "test", "member@example.test"), versions.findCurrentVersion(7L));
    }

}
