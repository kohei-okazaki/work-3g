package jp.co.ha.business.dashboarduser.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import jp.co.ha.business.user.service.DashboardUserService;
import jp.co.ha.db.entity.DashboardUserInfo;

/**
 * 管理者による一般利用者の更新の回帰テスト。
 *
 * @version 1.0.0
 */
public class DashboardUserEditServiceTest {

    /**
     * 対象が見つからない場合は更新しない。
     *
     * @throws Exception
     *     業務処理に失敗した場合
     */
    @Test
    void requiresExistingDashboardUser() throws Exception {
        var dashboardUserService = mock(DashboardUserService.class);
        var service = new DashboardUserEditServiceImpl(dashboardUserService);
        var dashboardUserInfo = new DashboardUserInfo();
        dashboardUserInfo.setSeqUserId(4L);
        assertFalse(service.edit(dashboardUserInfo));
        verify(dashboardUserService, never()).updateSelectiveById(any());
        when(dashboardUserService.findById(4L)).thenReturn(Optional.of(dashboardUserInfo));
        assertTrue(service.edit(dashboardUserInfo));
        verify(dashboardUserService).updateSelectiveById(dashboardUserInfo);
    }

}
