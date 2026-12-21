package jp.co.ha.business.appuser.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import jp.co.ha.business.user.service.DashboardUserAccountService;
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
    void requiresExistingUser() throws Exception {
        var users = mock(DashboardUserAccountService.class);
        var service = new DashboardUserEditServiceImpl(users);
        var row = new DashboardUserInfo();
        row.setSeqUserId(4L);
        assertFalse(service.edit(row));
        verify(users, never()).updateSelectiveById(any());
        when(users.findById(4L)).thenReturn(Optional.of(row));
        assertTrue(service.edit(row));
        verify(users).updateSelectiveById(row);
    }

}
