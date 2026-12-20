package jp.co.ha.business.appuser.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import jp.co.ha.business.user.service.UserAccountService;
import jp.co.ha.db.entity.DashboardUserInfo;

/**
 * 管理者による一般利用者の更新の回帰テスト。
 *
 * @version 1.0.0
 */
public class AppUserMaintenanceServiceTest {

    /**
     * 対象が見つからない場合は更新しない。
     *
     * @throws Exception
     *     業務処理に失敗した場合
     */
    @Test
    void requiresExistingUser() throws Exception {
        var users = mock(UserAccountService.class);
        var service = new AppUserMaintenanceServiceImpl(users);
        var row = new DashboardUserInfo();
        row.setSeqUserId(4L);
        assertFalse(service.edit(row));
        verify(users, never()).updateUserById(any());
        when(users.findById(4L)).thenReturn(Optional.of(row));
        assertTrue(service.edit(row));
        verify(users).updateUserById(row);
    }

}
