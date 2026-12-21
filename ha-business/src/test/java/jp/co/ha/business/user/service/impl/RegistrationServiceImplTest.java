package jp.co.ha.business.user.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import jp.co.ha.business.user.service.AuthenticationAttemptService;
import jp.co.ha.business.user.dto.PendingRegistration;
import jp.co.ha.business.user.dto.UserDto;
import jp.co.ha.business.user.service.UserAccountService;
import jp.co.ha.common.aws.AwsSesComponent;
import jp.co.ha.common.aws.AwsSesComponent.RecoveryDeliveryResult;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.mapper.UserRecoveryThrottleMapper;

/**
 * メール本人確認より前のアカウント照会と重複登録がないことを検証する。
 *
 * @version 1.0.0
 */
public class RegistrationServiceImplTest {

    /** 登録確認コードの宛先 */
    private static final String ADDRESS = "applicant@example.test";
    /** テストの接続元 */
    private static final String SOURCE = "192.0.2.1";
    /** 登録要求の制限 */
    private AuthenticationAttemptService authenticationAttemptService = mock(AuthenticationAttemptService.class);
    /** コードの受け取り先 */
    private AwsSesComponent ses = mock(AwsSesComponent.class);
    /** 排他制御用の行 */
    private UserRecoveryThrottleMapper throttle = mock(UserRecoveryThrottleMapper.class);
    /** アカウント照会と登録 */
    private UserAccountService userAccountService = mock(UserAccountService.class);
    /** 検証対象 */
    private RegistrationServiceImpl registrationService = new RegistrationServiceImpl(authenticationAttemptService, ses, throttle, userAccountService);

    /** 送信上限・送信拒否では確定対象を保持せず、登録状態も照会しない。 */
    @Test
    void refusesLimitedAndUndeliveredRegistrations() {
        var user = new UserDto();
        user.setMailAddress(ADDRESS);
        assertTrue(registrationService.issue(user, "input", SOURCE).isEmpty());
        verifyNoInteractions(userAccountService, ses, throttle);
        when(authenticationAttemptService.allowRegistration(ADDRESS, SOURCE)).thenReturn(true);
        when(ses.sendRegistrationCode(eq(ADDRESS), anyString())).thenReturn(RecoveryDeliveryResult.UNKNOWN);
        assertTrue(registrationService.issue(user, "input", SOURCE).isEmpty());
        verify(userAccountService, never()).isExistByMailAddress(anyString());
    }

    /**
     * コード不一致・期限切れでは照会せず、確認済みでも既存ユーザは上書きしない。
     *
     * @throws BaseException
     *     登録処理に失敗した場合
     */
    @Test
    void checksOwnershipBeforeLookingUpTheAccount() throws BaseException {
        var user = new UserDto();
        user.setMailAddress(ADDRESS);
        when(authenticationAttemptService.allowRegistration(ADDRESS, SOURCE)).thenReturn(true);
        when(ses.sendRegistrationCode(eq(ADDRESS), anyString())).thenReturn(RecoveryDeliveryResult.ACCEPTED);
        var pending = registrationService.issue(user, "input", SOURCE).orElseThrow();
        var code = ArgumentCaptor.forClass(String.class);
        verify(ses).sendRegistrationCode(eq(ADDRESS), code.capture());
        assertTrue(code.getValue().matches("[0-9]{8}"));
        assertFalse(registrationService.complete(pending, null));
        assertFalse(registrationService.complete(pending, ""));
        assertFalse(registrationService.complete(pending, "invalid!"));
        assertFalse(registrationService.complete(new PendingRegistration(user, code.getValue(), Instant.now()), code.getValue()));
        verifyNoInteractions(throttle);
        verify(userAccountService, never()).isExistByMailAddress(anyString());
        when(throttle.currentUtcTime()).thenReturn(LocalDateTime.now());
        when(userAccountService.isExistByMailAddress(ADDRESS)).thenReturn(true);
        assertTrue(registrationService.complete(pending, code.getValue()));
        var order = inOrder(throttle, userAccountService);
        order.verify(throttle).countAttempt(eq("REGISTER_LOCK"), any(), any(), any(), eq(1));
        order.verify(userAccountService).isExistByMailAddress(ADDRESS);
        verify(userAccountService, never()).executeRegistUser(any());

        var fresh = new UserDto();
        fresh.setMailAddress("new-applicant@example.test");
        var freshRequest = new PendingRegistration(fresh, "00000007", Instant.now().plusSeconds(30));
        fresh.setMailAddress("changed@example.test");
        assertTrue(registrationService.complete(freshRequest, "00000007"));
        verify(userAccountService).executeRegistUser(argThat(dto -> "new-applicant@example.test".equals(dto.getMailAddress())));
    }
}
