package jp.co.ha.business.recovery.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import jp.co.ha.business.config.PasswordConfig;
import jp.co.ha.business.db.crud.DashboardUserRecoveryCreateService;
import jp.co.ha.business.db.crud.DashboardUserRecoveryDeleteService;
import jp.co.ha.business.db.crud.DashboardUserRecoverySearchService;
import jp.co.ha.business.db.crud.DashboardUserRecoveryUpdateService;
import jp.co.ha.business.recovery.RecoveryDeniedException;
import jp.co.ha.business.recovery.RecoveryGrant;
import jp.co.ha.business.recovery.RecoverySecrets;
import jp.co.ha.business.recovery.RecoverySettings;
import jp.co.ha.common.aws.AwsSesComponent.RecoveryDeliveryResult;
import jp.co.ha.common.crypt.AesCrypter;
import jp.co.ha.db.dto.DashboardUserRecoveryInfo;
import jp.co.ha.db.dto.RecoveryMailRequest;
import jp.co.ha.db.dto.RecoveryToken;

/**
 * 回復の照合、更新の対象制限、送信依頼の処理境界を検証する。
 *
 * @version 1.0.0
 */
public class DashboardUserRecoveryServiceTest {

    /** 有効な回復状態の固定期限 */
    private static final LocalDateTime EXPIRES = LocalDateTime.of(2099, 1, 1, 0, 0);

    /**
     * 確認済みの入力を新規登録と同じ方式でハッシュ化し、対象行とトークン行だけを更新することを確認する。
     */
    @Test
    void derivesThePasswordFromTheVerifiedDashboardUserAndConsumesItsToken() {
        var search = mock(DashboardUserRecoverySearchService.class);
        var update = mock(DashboardUserRecoveryUpdateService.class);
        var encoder = new PasswordConfig().passwordEncoder();
        var crypt = mock(AesCrypter.class);
        var service = new DashboardUserRecoveryServiceImpl(encoder, crypt, search, update);
        var dashboardUserRecoveryInfo = new DashboardUserRecoveryInfo(12L, "registered-ciphertext", 2L);
        var token = new RecoveryToken(34L, 12L, 2L, RecoverySecrets.addressFingerprint(dashboardUserRecoveryInfo.encryptedAddress()), EXPIRES);
        String value = RecoverySecrets.newToken();
        when(search.findValidTokenByDigest(12L, RecoverySecrets.digest(value))).thenReturn(token);
        when(search.findActiveDashboardUser(12L)).thenReturn(dashboardUserRecoveryInfo);
        when(search.findValidToken(34L)).thenReturn(token);
        when(crypt.decrypt(dashboardUserRecoveryInfo.encryptedAddress())).thenReturn("registered@example.test");
        when(search.lockActiveDashboardUser(12L)).thenReturn(dashboardUserRecoveryInfo);
        when(search.lockToken(34L)).thenReturn(token);
        when(update.consumeToken(34L, 12L)).thenReturn(1);

        var grant = service.openLink(12L, value);
        assertEquals(new RecoveryGrant(12L, 34L, 2L, EXPIRES), grant);
        service.checkGrant(grant);
        assertThrows(RecoveryDeniedException.class, () -> service.preparePassword(grant, "short"));
        verifyNoInteractions(update);
        var confirmation = service.preparePassword(grant, "NewPassword12-テスト用入力");
        assertEquals("registered@example.test", confirmation.address());
        assertTrue(encoder.matches("NewPassword12-テスト用入力", confirmation.passwordHash()));
        when(update.resetPassword(12L, 2L, confirmation.passwordHash())).thenReturn(1);
        service.resetPassword(grant, confirmation.passwordHash());

        InOrder updates = inOrder(search, update);
        updates.verify(search).lockActiveDashboardUser(12L);
        updates.verify(search).lockToken(34L);
        updates.verify(update).resetPassword(12L, 2L, confirmation.passwordHash());
        updates.verify(update).consumeToken(34L, 12L);
    }

    /**
     * 旧バージョンと異なる登録アドレスの回復状態を拒否し、パスワードを更新しないことを確認する。
     */
    @Test
    void doesNotUpdateAStaleOrMismatchedGrant() {
        var search = mock(DashboardUserRecoverySearchService.class);
        var update = mock(DashboardUserRecoveryUpdateService.class);
        var encoder = new PasswordConfig().passwordEncoder();
        var service = new DashboardUserRecoveryServiceImpl(encoder, mock(AesCrypter.class),
                search, update);
        var grant = new RecoveryGrant(12L, 34L, 2L, EXPIRES);
        assertThrows(RecoveryDeniedException.class, () -> service.openLink(12L, "invalid-format"));
        assertThrows(RecoveryDeniedException.class, () -> service.resetPassword(grant, "a".repeat(64)));
        verifyNoInteractions(search, update);

        when(search.lockActiveDashboardUser(12L)).thenReturn(new DashboardUserRecoveryInfo(12L, "cipher-changed", 2L));
        when(search.lockToken(34L)).thenReturn(
                new RecoveryToken(34L, 12L, 2L, RecoverySecrets.addressFingerprint("original-cipher"), EXPIRES));
        assertThrows(RecoveryDeniedException.class, () -> service.resetPassword(grant, encoder.encode("unrelated")));
        verify(update, never()).resetPassword(anyLong(), anyLong(), anyString());
        verify(update, never()).consumeToken(anyLong(), anyLong());
    }

    /**
     * 発行制限付きの受付、回復用トークンの発行、明示的な拒否時だけの再試行を確認する。
     */
    @Test
    void queuesEncryptedAddressesAndRetriesOnlyWhenRejected() {
        var create = mock(DashboardUserRecoveryCreateService.class);
        var search = mock(DashboardUserRecoverySearchService.class);
        var update = mock(DashboardUserRecoveryUpdateService.class);
        var delete = mock(DashboardUserRecoveryDeleteService.class);
        var crypt = mock(AesCrypter.class);
        var settings = new RecoverySettings(15, 20, 3, 45, 600, 60, 2);
        var queue = new RecoveryMailQueueServiceImpl(crypt, settings, create, search, update, delete);
        when(crypt.encrypt("member@example.test")).thenReturn("cipher");
        when(crypt.decrypt("cipher")).thenReturn("member@example.test");
        when(search.lockNextRequest()).thenReturn(new RecoveryMailRequest(23L, "cipher", 0));
        when(search.findByAddress("cipher")).thenReturn(List.of(new DashboardUserRecoveryInfo(12L, "cipher", 2L)));
        when(update.markSending(23L)).thenReturn(1);
        when(create.insertToken(eq(12L), any(byte[].class), eq(2L), anyString(),
                any(LocalDateTime.class))).thenReturn(1);
        when(update.retry(23L, 60)).thenReturn(1);

        queue.requestMail("member@example.test", "local-source");
        assertTrue(queue.allowLinkCheck("local-source"));
        verify(create).enqueue("cipher", 600);
        var delivery = queue.prepareNext().orElseThrow();
        assertTrue(RecoverySecrets.isToken(delivery.token()));
        assertEquals("member@example.test", delivery.address());
        assertFalse(delivery.toString().contains(delivery.token()));
        queue.finish(delivery, RecoveryDeliveryResult.UNKNOWN);
        verify(update, never()).revokeUnsentToken(any(byte[].class));
        verify(delete).deleteRequest(23L);
        queue.finish(delivery, RecoveryDeliveryResult.RETRYABLE_REJECTION);
        verify(update).revokeUnsentToken(RecoverySecrets.digest(delivery.token()));
        verify(update).retry(23L, 60);

        queue.cleanExpired();
        verify(delete).deleteExpiredThrottle();
        verify(delete).deleteExpiredTokens();
    }
}
