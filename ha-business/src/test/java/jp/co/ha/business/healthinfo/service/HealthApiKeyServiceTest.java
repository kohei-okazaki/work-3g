package jp.co.ha.business.healthinfo.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.user.service.DashboardUserService;
import jp.co.ha.common.exception.ApiException;
import jp.co.ha.db.dto.DashboardUserRecoveryInfo;
import jp.co.ha.db.entity.DashboardUserInfo;
import jp.co.ha.db.mapper.DashboardUserInfoMapper;
import jp.co.ha.db.mapper.HealthApiKeyMapper;

/**
 * 発行に必要な本人確認とキーの用途制限を検証する。
 *
 * @version 1.0.0
 */
public class HealthApiKeyServiceTest {

    /** 同じパスワードで再発行しても異なるキーになり、平文を永続化しない。 */
    @Test
    void rotatesOnlyAfterVerification() {
        var users = mock(DashboardUserInfoMapper.class);
        var keys = mock(HealthApiKeyMapper.class);
        var encoder = mock(PasswordEncoder.class);
        var service = new HealthApiKeyService(users, keys, encoder);
        var owner = new DashboardUserInfo();
        owner.setPassword("stored");
        when(users.lockActiveDashboardUser(7)).thenReturn(new DashboardUserRecoveryInfo(7, "fixture", 3));
        when(users.findActiveById(7L)).thenReturn(owner);
        when(encoder.matches("current", "stored")).thenReturn(true);
        assertTrue(service.issueExternal(7, 2, "current", false, false).isEmpty());
        assertTrue(service.issueExternal(7, 3, "wrong", false, false).isEmpty());
        assertFalse(service.revokeExternal(7, 3, "wrong"));
        assertFalse(service.revokeExternal(8, 3, "current"));
        assertFalse(service.revokeExternal(7, 3, ""));
        verifyNoInteractions(keys);

        when(keys.insert(eq(7L), any(), eq(true), eq(false), eq(false))).thenReturn(1, 1, 0);
        String first = service.issueExternal(7, 3, "current", false, false).orElseThrow();
        String second = service.issueExternal(7, 3, "current", false, false).orElseThrow();
        assertTrue(first.matches("[0-9a-f]{64}"));
        assertFalse(first.equals(second));
        var hashes = ArgumentCaptor.forClass(byte[].class);
        verify(keys, times(2)).insert(eq(7L), hashes.capture(), eq(true), eq(false), eq(false));
        assertArrayEquals(HealthApiKeyDigest.of(first), hashes.getAllValues().getFirst());
        assertArrayEquals(HealthApiKeyDigest.of(second), hashes.getValue());
        assertTrue(service.revokeExternal(7, 3, "current"));
        verify(keys, times(3)).revokeExternal(7);
        assertThrows(IllegalStateException.class, () -> service.issueExternal(7, 3, "current", false, false));
    }

    /**
     * 一時キーでは照会できず、別の利用者にも再送にも使用できない。
     *
     * @throws Exception
     *     一時キーの発行・認証に失敗した場合
     */
    @Test
    void limitsRegistrationToOneUse() throws Exception {
        var keys = mock(HealthApiKeyMapper.class);
        var users = mock(DashboardUserService.class);
        var service = new HealthApiKeyService(null, keys, null);
        var access = new HealthApiAccessService(users, keys);
        when(users.findApiUsableById(anyLong())).thenReturn(Optional.of(new DashboardUserInfo()));
        when(keys.insert(eq(7L), any(), eq(false), eq(false), eq(false))).thenReturn(1);
        String temporary = service.issueRegistration(7);
        byte[] digest = HealthApiKeyDigest.of(temporary);
        verify(keys).insert(7, digest, false, false, false);
        when(keys.consumeRegistration(7, digest)).thenReturn(1, 0);
        assertThrows(ApiException.class, () -> access.checkNutritionUse(7L, temporary));
        verify(keys, never()).consumeRegistration(anyLong(), any());
        assertThrows(ApiException.class, () -> access.checkApiUse(7L, temporary, false));
        verify(keys, never()).consumeRegistration(anyLong(), any());
        assertThrows(ApiException.class, () -> access.checkApiUse(8L, temporary, true));
        access.checkApiUse(7L, temporary, true);
        assertThrows(ApiException.class, () -> access.checkApiUse(7L, temporary, true));
        assertThrows(ApiException.class, () -> access.checkApiUse(7L, null, true));
        assertThrows(ApiException.class, () -> access.checkApiUse(7L, "z".repeat(64), true));
        assertThrows(BusinessException.class, () -> service.issueRegistration(8));
    }
}
