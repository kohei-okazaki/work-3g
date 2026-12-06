package jp.co.ha.business.recovery;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.test.util.ReflectionTestUtils;

import jp.co.ha.business.component.UserComponent;
import jp.co.ha.business.db.crud.create.AccountRecoveryCreateService;
import jp.co.ha.business.db.crud.delete.AccountRecoveryDeleteService;
import jp.co.ha.business.db.crud.read.AccountRecoverySearchService;
import jp.co.ha.business.db.crud.update.AccountRecoveryUpdateService;
import jp.co.ha.business.recovery.impl.AccountRecoveryServiceImpl;
import jp.co.ha.business.recovery.impl.RecoveryMailQueueServiceImpl;
import jp.co.ha.common.aws.AwsSesComponent.RecoveryDeliveryResult;
import jp.co.ha.common.crypt.AesCrypter;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.entity.custom.RecoveryAccount;
import jp.co.ha.db.entity.custom.RecoveryMailRequest;
import jp.co.ha.db.entity.custom.RecoveryToken;

/**
 * 回復の照合、更新の対象制限、送信依頼の処理境界を検証する。
 *
 * @version 1.0.0
 */
public class AccountRecoveryServiceTest {

    /** 有効な回復状態の固定期限 */
    private static final LocalDateTime EXPIRES = LocalDateTime.of(2099, 1, 1, 0, 0);

    /**
     * 保存用ハッシュがDB由来の登録アドレスから作成され、対象行とトークン行だけを更新することを確認する。
     *
     * @throws BaseException
     *     モックしたハッシュの作成に失敗した場合
     */
    @Test
    void derivesThePasswordFromTheVerifiedAccountAndConsumesItsToken() throws BaseException {
        var search = mock(AccountRecoverySearchService.class);
        var update = mock(AccountRecoveryUpdateService.class);
        var users = mock(UserComponent.class);
        var crypt = mock(AesCrypter.class);
        var service = new AccountRecoveryServiceImpl(users, crypt);
        ReflectionTestUtils.setField(service, "searchService", search);
        ReflectionTestUtils.setField(service, "updateService", update);
        var account = new RecoveryAccount(12L, "registered-ciphertext", 2L);
        var token = new RecoveryToken(34L, 12L, 2L, RecoverySecrets.addressFingerprint(account.encryptedAddress()), EXPIRES);
        String value = RecoverySecrets.newToken();
        when(search.findValidTokenByDigest(12L, RecoverySecrets.digest(value))).thenReturn(token);
        when(search.findActiveAccount(12L)).thenReturn(account);
        when(search.findValidToken(34L)).thenReturn(token);
        when(crypt.decrypt(account.encryptedAddress())).thenReturn("registered@example.test");
        when(users.getHashPassword("NewPassword12", "registered@example.test")).thenReturn("stored-hash");
        when(search.lockActiveAccount(12L)).thenReturn(account);
        when(search.lockToken(34L)).thenReturn(token);
        when(update.resetPassword(12L, 2L, "stored-hash")).thenReturn(1);
        when(update.consumeToken(34L, 12L)).thenReturn(1);

        var grant = service.openLink(12L, value);
        assertEquals(new RecoveryGrant(12L, 34L, 2L, EXPIRES), grant);
        service.checkGrant(grant);
        var confirmation = service.preparePassword(grant, "NewPassword12");
        assertEquals("registered@example.test", confirmation.address());
        assertEquals("stored-hash", confirmation.passwordHash());
        service.resetPassword(grant, confirmation.passwordHash());

        InOrder updates = inOrder(search, update);
        updates.verify(search).lockActiveAccount(12L);
        updates.verify(search).lockToken(34L);
        updates.verify(update).resetPassword(12L, 2L, "stored-hash");
        updates.verify(update).consumeToken(34L, 12L);
    }

    /**
     * 旧バージョンと異なる登録アドレスの回復状態を拒否し、パスワードを更新しないことを確認する。
     */
    @Test
    void doesNotUpdateAStaleOrMismatchedGrant() {
        var search = mock(AccountRecoverySearchService.class);
        var update = mock(AccountRecoveryUpdateService.class);
        var service = new AccountRecoveryServiceImpl(mock(UserComponent.class), mock(AesCrypter.class));
        ReflectionTestUtils.setField(service, "searchService", search);
        ReflectionTestUtils.setField(service, "updateService", update);
        var grant = new RecoveryGrant(12L, 34L, 2L, EXPIRES);
        assertThrows(RecoveryDeniedException.class, () -> service.openLink(12L, "invalid-format"));
        verifyNoInteractions(search, update);

        when(search.lockActiveAccount(12L)).thenReturn(new RecoveryAccount(12L, "cipher-changed", 2L));
        when(search.lockToken(34L)).thenReturn(
                new RecoveryToken(34L, 12L, 2L, RecoverySecrets.addressFingerprint("original-cipher"), EXPIRES));
        assertThrows(RecoveryDeniedException.class, () -> service.resetPassword(grant, "hash"));
        verify(update, never()).resetPassword(anyLong(), anyLong(), anyString());
        verify(update, never()).consumeToken(anyLong(), anyLong());
    }

    /**
     * 発行制限付きの受付、回復用トークンの発行、明示的な拒否時だけの再試行を確認する。
     */
    @Test
    void queuesEncryptedAddressesAndRetriesOnlyWhenRejected() {
        var create = mock(AccountRecoveryCreateService.class);
        var search = mock(AccountRecoverySearchService.class);
        var update = mock(AccountRecoveryUpdateService.class);
        var delete = mock(AccountRecoveryDeleteService.class);
        var crypt = mock(AesCrypter.class);
        var settings = new RecoverySettings(15, 20, 3, 45, 600, 60, 2);
        var queue = new RecoveryMailQueueServiceImpl(crypt, settings);
        ReflectionTestUtils.setField(queue, "createService", create);
        ReflectionTestUtils.setField(queue, "searchService", search);
        ReflectionTestUtils.setField(queue, "updateService", update);
        ReflectionTestUtils.setField(queue, "deleteService", delete);
        when(crypt.encrypt("member@example.test")).thenReturn("cipher");
        when(crypt.decrypt("cipher")).thenReturn("member@example.test");
        when(search.lockNextRequest()).thenReturn(new RecoveryMailRequest(23L, "cipher", 0));
        when(search.findByAddress("cipher")).thenReturn(List.of(new RecoveryAccount(12L, "cipher", 2L)));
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
