package jp.co.ha.business.recovery.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import jp.co.ha.business.db.crud.impl.DashboardUserRecoveryCreateServiceImpl;
import jp.co.ha.business.db.crud.impl.DashboardUserRecoveryDeleteServiceImpl;
import jp.co.ha.business.db.crud.impl.DashboardUserRecoverySearchServiceImpl;
import jp.co.ha.business.db.crud.impl.DashboardUserRecoveryUpdateServiceImpl;
import jp.co.ha.business.recovery.RecoverySecrets;
import jp.co.ha.business.recovery.RecoverySettings;
import jp.co.ha.business.recovery.service.RecoveryMailQueueService.Delivery;
import jp.co.ha.common.aws.AwsSesComponent.RecoveryDeliveryResult;
import jp.co.ha.common.crypt.AesCrypter;
import jp.co.ha.db.dto.DashboardUserRecoveryInfo;
import jp.co.ha.db.dto.RecoveryMailRequest;
import jp.co.ha.db.mapper.DashboardUserInfoMapper;
import jp.co.ha.db.mapper.UserRecoveryMailRequestMapper;
import jp.co.ha.db.mapper.UserRecoveryThrottleMapper;
import jp.co.ha.db.mapper.UserRecoveryTokenMapper;

/**
 * 回復メールの受付制限、送信権の取得、送信結果に応じたトークンと依頼の処理を検証する。
 *
 * @version 1.0.0
 */
@ExtendWith(MockitoExtension.class)
public class RecoveryMailQueueServiceTest {

    /** 合成した送信先 */
    private static final String ADDRESS = "recipient@example.test";
    /** 登録宛先と発行バージョン */
    private static final DashboardUserRecoveryInfo DASHBOARD_USER_RECOVERY_INFO = new DashboardUserRecoveryInfo(12L, "cipher", 2L);
    /** 一般利用者の永続化境界 */
    @Mock
    private DashboardUserInfoMapper dashboardUserInfoMapper;
    /** 回復トークンの永続化境界 */
    @Mock
    private UserRecoveryTokenMapper tokens;
    /** 受付制限とメール依頼の永続化境界 */
    @Mock
    private UserRecoveryMailRequestMapper mail;
    /** 回数制限の永続化境界 */
    @Mock
    private UserRecoveryThrottleMapper throttle;
    /** 送信先の暗号化・復号 */
    @Mock
    private AesCrypter crypter;
    /** 依頼とトークンの登録処理 */
    @InjectMocks
    private DashboardUserRecoveryCreateServiceImpl dashboardUserRecoveryCreateService;
    /** 送信対象の検索処理 */
    @InjectMocks
    private DashboardUserRecoverySearchServiceImpl dashboardUserRecoverySearchService;
    /** 送信状態とトークンの更新処理 */
    @InjectMocks
    private DashboardUserRecoveryUpdateServiceImpl dashboardUserRecoveryUpdateService;
    /** 依頼と期限切れデータの削除処理 */
    @InjectMocks
    private DashboardUserRecoveryDeleteServiceImpl dashboardUserRecoveryDeleteService;
    /** 受付から送信結果の反映までを行う検証対象 */
    private RecoveryMailQueueServiceImpl recoveryMailQueueService;

    /**
     * 試行回数の上限を送信元・宛先・リンクで区別できるように設定する。
     */
    @BeforeEach
    void setUp() {
        var settings = new RecoverySettings(15, 20, 3, 45, 600, 60, 2);
        recoveryMailQueueService = new RecoveryMailQueueServiceImpl(crypter, settings,
                dashboardUserRecoveryCreateService, dashboardUserRecoverySearchService,
                dashboardUserRecoveryUpdateService, dashboardUserRecoveryDeleteService);
    }

    /**
     * 送信元の上限を超えた場合は宛先を処理しない。
     */
    @Test
    void stopsBeforeEncryptionWhenSourceLimitIsExceeded() {
        when(throttle.getAttempts(eq("MAIL_SOURCE"), eq(RecoverySecrets.digest("source")), any())).thenReturn(21);
        recoveryMailQueueService.requestMail(ADDRESS, "source");
        verifyNoInteractions(crypter, dashboardUserInfoMapper, tokens);
        verify(mail, never()).enqueue(anyString(), anyLong());
    }

    /**
     * 宛先の上限までは暗号文を登録し、超過した依頼は登録しない。
     */
    @Test
    void limitsRequestsByDigestOfEncryptedAddress() {
        when(crypter.encrypt(ADDRESS)).thenReturn("cipher");
        byte[] key = RecoverySecrets.digest("cipher");
        when(throttle.getAttempts(eq("MAIL_SOURCE"), any(byte[].class), any())).thenReturn(20);
        when(throttle.getAttempts(eq("ADDRESS"), eq(key), any())).thenReturn(3, 4);

        recoveryMailQueueService.requestMail(ADDRESS, "first");
        recoveryMailQueueService.requestMail(ADDRESS, "second");

        verify(mail).enqueue("cipher", 600);
        verify(throttle, times(2)).countAttempt(eq("ADDRESS"), eq(key), any(), any(), eq(4));
        verifyNoInteractions(dashboardUserInfoMapper, tokens);
    }

    /**
     * リンク確認の制限をメール受付とは独立して同じ集計期間で判定する。
     */
    @Test
    void checksTheIncrementedLinkCountWithinTheConfiguredWindow() {
        byte[] key = RecoverySecrets.digest("source");
        when(throttle.getAttempts(eq("LINK_SOURCE"), eq(key), any())).thenReturn(45, 46);
        assertTrue(recoveryMailQueueService.allowLinkCheck("source"));
        assertFalse(recoveryMailQueueService.allowLinkCheck("source"));

        var start = ArgumentCaptor.forClass(LocalDateTime.class);
        var end = ArgumentCaptor.forClass(LocalDateTime.class);
        var calls = inOrder(throttle);
        calls.verify(throttle).countAttempt(eq("LINK_SOURCE"), eq(key), start.capture(), end.capture(), eq(46));
        calls.verify(throttle).getAttempts("LINK_SOURCE", key, start.getValue());
        assertEquals(start.getValue().plusMinutes(15), end.getValue());
    }

    /**
     * 暗号化に失敗した場合に平文のまま登録しない。
     *
     * @param encrypted
     *     不正な暗号化結果
     */
    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void neverQueuesPlaintextOnEncryptionFailure(String encrypted) {
        when(crypter.encrypt(ADDRESS)).thenReturn(encrypted);
        var error = assertThrows(IllegalStateException.class,
                () -> recoveryMailQueueService.requestMail(ADDRESS, "source"));
        assertFalse(error.toString().contains(ADDRESS));
        verify(mail, never()).enqueue(any(), anyLong());
    }

    /**
     * 待機中の依頼がなければ一般利用者を照合しない。
     */
    @Test
    void skipsEmptyQueue() {
        assertTrue(recoveryMailQueueService.prepareNext().isEmpty());
        verify(mail).lockNextRequest();
        verifyNoMoreInteractions(mail);
        verifyNoInteractions(dashboardUserInfoMapper, crypter, tokens);
    }

    /**
     * 未登録または複数の一般利用者に該当する依頼は宛先を復号せずに除去する。
     *
     * @param duplicate
     *     複数の一般利用者が見つかる場合はtrue
     */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void discardsRequestsWithoutUniqueRecipient(boolean duplicate) {
        when(mail.lockNextRequest()).thenReturn(new RecoveryMailRequest(23L, "cipher", 0));
        when(dashboardUserInfoMapper.findByAddress("cipher")).thenReturn(duplicate
                ? List.of(DASHBOARD_USER_RECOVERY_INFO, new DashboardUserRecoveryInfo(13L, "cipher", 1L)) : List.of());

        assertTrue(recoveryMailQueueService.prepareNext().isEmpty());
        verify(mail).deleteRequest(23L);
        verify(mail, never()).markSending(anyLong());
        verifyNoInteractions(crypter);
    }

    /**
     * 登録先を復号できない依頼を送信対象から外す。
     *
     * @param address
     *     不正な復号結果
     */
    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void discardsUnreadableRecipient(String address) {
        pendingRequest(address);
        assertTrue(recoveryMailQueueService.prepareNext().isEmpty());
        verify(mail).deleteRequest(23L);
        verify(mail, never()).markSending(anyLong());
    }

    /**
     * 送信権を取得できない場合は別の処理の依頼を削除せず、トークンも発行しない。
     */
    @Test
    void leavesRequestIntactAfterLosingClaim() {
        pendingRequest(ADDRESS);
        assertTrue(recoveryMailQueueService.prepareNext().isEmpty());
        verify(mail).markSending(23L);
        verify(mail, never()).deleteRequest(anyLong());
        verify(dashboardUserInfoMapper).findByAddress("cipher");
        verifyNoMoreInteractions(dashboardUserInfoMapper, tokens);
    }

    /**
     * 発行情報を書き込めなければメールの送信情報を返さない。
     */
    @Test
    void refusesDeliveryWhenTokenInsertFails() {
        pendingRequest(ADDRESS);
        when(mail.markSending(23L)).thenReturn(1);
        assertThrows(IllegalStateException.class, recoveryMailQueueService::prepareNext);
        verify(tokens).insertToken(eq(12L), any(byte[].class), eq(2L),
                eq(RecoverySecrets.addressFingerprint("cipher")), any());
    }

    /**
     * 送信情報だけが秘密値を持ち、DBにはダイジェスト、ログ用表現には識別情報だけを渡す。
     */
    @Test
    void keepsTokenAndAddressOutOfDeliveryDescription() {
        pendingRequest(ADDRESS);
        when(mail.markSending(23L)).thenReturn(1);
        when(tokens.insertToken(eq(12L), any(byte[].class), eq(2L), anyString(), any())).thenReturn(1);

        var delivery = recoveryMailQueueService.prepareNext().orElseThrow();

        assertEquals(2, delivery.attempts());
        assertFalse(delivery.toString().contains(ADDRESS));
        assertFalse(delivery.toString().contains(delivery.token()));
        verify(tokens).insertToken(12L, RecoverySecrets.digest(delivery.token()), 2L,
                RecoverySecrets.addressFingerprint("cipher"), delivery.issuedAt());
    }

    /**
     * 明示的な拒否のときだけ失効し、一時拒否で再試行を予約できた場合だけ依頼を残す。
     *
     * @param result
     *     配信結果
     * @param attempts
     *     今回を含む送信回数
     * @param revoked
     *     失効処理の期待回数
     * @param retry
     *     再試行予約の期待回数
     * @param reserved
     *     再試行予約の更新件数
     */
    @ParameterizedTest
    @CsvSource({
            "ACCEPTED,1,0,0,0", "UNKNOWN,1,0,0,0", "REJECTED,1,1,0,0",
            "RETRYABLE_REJECTION,1,1,1,1", "RETRYABLE_REJECTION,1,1,1,0", "RETRYABLE_REJECTION,2,1,0,0"
    })
    void finalizesOnlyUnretryableRequests(RecoveryDeliveryResult result, int attempts, int revoked,
            int retry, int reserved) {
        var delivery = new Delivery(23L, 12L, ADDRESS, RecoverySecrets.newToken(), attempts, LocalDateTime.now());
        if (retry == 1) {
            when(mail.retry(23L, 60)).thenReturn(reserved);
        }

        recoveryMailQueueService.finish(delivery, result);

        verify(tokens, times(revoked)).revokeUnsentToken(RecoverySecrets.digest(delivery.token()));
        verify(mail, times(retry)).retry(23L, 60);
        verify(mail, times(1 - reserved)).deleteRequest(23L);
        verifyNoMoreInteractions(dashboardUserInfoMapper, mail, tokens, throttle);
    }

    /**
     * 期限切れの各種データを削除し、送信結果不明の件数だけを報告する。
     */
    @Test
    void reportsOnlyExpiredSendingRequests() {
        when(mail.deleteExpiredSending()).thenReturn(3);
        assertEquals(3, recoveryMailQueueService.cleanExpired());
        verify(mail).deleteExpiredPending();
        verify(throttle).deleteExpiredThrottle();
        verify(tokens).deleteExpiredTokens();
        verify(mail, never()).deleteRequest(anyLong());
    }

    /**
     * 一度送信を試みた依頼に対応する登録情報を用意する。
     *
     * @param address
     *     登録先の復号結果
     */
    private void pendingRequest(String address) {
        when(mail.lockNextRequest()).thenReturn(new RecoveryMailRequest(23L, "cipher", 1));
        when(dashboardUserInfoMapper.findByAddress("cipher")).thenReturn(List.of(DASHBOARD_USER_RECOVERY_INFO));
        when(crypter.decrypt("cipher")).thenReturn(address);
    }
}
