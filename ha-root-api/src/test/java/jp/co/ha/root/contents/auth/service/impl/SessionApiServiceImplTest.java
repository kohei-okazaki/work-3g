package jp.co.ha.root.contents.auth.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import jp.co.ha.business.user.service.RootUserQueryService;
import jp.co.ha.db.dto.CompositeRootUserInfo;
import jp.co.ha.root.contents.auth.AuthInfo;
import jp.co.ha.root.contents.auth.RootSession;

/**
 * ログイン後の管理者ログイン情報と権限の変更を検証する。
 *
 * @version 1.0.0
 */
public class SessionApiServiceImplTest {

    /**
     * 削除・期限切れ・無効な権限を拒否し、期限当日は有効とする。
     */
    @Test
    void checksCurrentRootLoginAndPrivileges() {
        var rootUserQueryService = mock(RootUserQueryService.class);
        var service = new SessionApiServiceImpl(rootUserQueryService);
        var rootAuthInfo = new AuthInfo();
        rootAuthInfo.setSeqRootLoginInfoId(42L);
        rootAuthInfo.setPassword("encoded-test-value");
        var session = RootSession.start(rootAuthInfo);
        var today = LocalDate.now();
        when(rootUserQueryService.findWithRolesById(42L))
                .thenReturn(List.of(row(true, today, "01")))
                .thenReturn(List.of(row(false, today.minusDays(1), "01")))
                .thenReturn(List.of(row(false, today, "unknown")))
                .thenReturn(List.of(row(false, today, "02")));
        assertTrue(service.currentRoles(session).isEmpty());
        assertTrue(service.currentRoles(session).isEmpty());
        assertTrue(service.currentRoles(session).isEmpty());
        var roles = service.currentRoles(session);
        assertEquals(1, roles.size());
        assertEquals("02", roles.getFirst().getAuthority());
        assertFalse(service.describe(null, "masked-token").toString().contains("masked-token"));
    }

    /**
     * 現在の状態と権限を持つテストデータを作成する。
     *
     * @param deleted
     *     削除済みか
     * @param expiration
     *     パスワード期限
     * @param role
     *     権限コード
     * @return 管理者検索結果
     */
    private CompositeRootUserInfo row(boolean deleted, LocalDate expiration, String role) {
        return new CompositeRootUserInfo(42L, 1L, 2L, deleted, "encoded-test-value",
                expiration, null, role, "テスト用", null, null);
    }
}
