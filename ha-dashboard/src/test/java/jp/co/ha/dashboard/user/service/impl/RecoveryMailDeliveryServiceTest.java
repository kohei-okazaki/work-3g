package jp.co.ha.dashboard.user.service.impl;

import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import jp.co.ha.business.io.file.properties.HealthInfoProperties;
import jp.co.ha.business.recovery.RecoveryMailQueueService;
import jp.co.ha.business.recovery.RecoveryMailQueueService.Delivery;
import jp.co.ha.common.aws.AwsSesComponent;
import jp.co.ha.common.aws.AwsSesComponent.RecoveryDeliveryResult;

/**
 * 送信ワーカーが設定済みのHTTPS URLだけを使い、SESの結果をキューに渡すことを検証する。
 *
 * @version 1.0.0
 */
public class RecoveryMailDeliveryServiceTest {

    /**
     * 登録宛先に対する送信が成否不明の場合に、その結果を保持処理へ引き継ぐ。
     */
    @Test
    void sendsToTheRegisteredAddressWithTheConfiguredHttpsUrl() {
        var queue = mock(RecoveryMailQueueService.class);
        var ses = mock(AwsSesComponent.class);
        var properties = mock(HealthInfoProperties.class);
        var delivery = new Delivery(42L, 12L, "member@example.test", "test-token", 1,
                LocalDateTime.of(2026, 12, 7, 23, 59));
        when(queue.prepareNext()).thenReturn(Optional.of(delivery));
        when(properties.healthInfoDashboardUrl()).thenReturn("https://dashboard.example.test/context");
        var body = Map.of("url", "https://dashboard.example.test/context/",
                "seq_user_id", "12", "token", "test-token");
        when(ses.sendAccountRecoveryMail(eq("member@example.test"), anyString(), eq(body)))
                .thenReturn(RecoveryDeliveryResult.UNKNOWN);

        new RecoveryMailDeliveryServiceImpl(queue, ses, properties).sendNext();

        verify(ses).sendAccountRecoveryMail(eq("member@example.test"), eq("パスワード再設定20261207"), eq(body));
        verify(queue).finish(delivery, RecoveryDeliveryResult.UNKNOWN);
    }

    /**
     * HTTPの起点が設定された場合はリンクを送信せず、トークンを失効する結果を返す。
     */
    @Test
    void declinesToSendARecoveryLinkOverPlainHttp() {
        var queue = mock(RecoveryMailQueueService.class);
        var ses = mock(AwsSesComponent.class);
        var properties = mock(HealthInfoProperties.class);
        var delivery = new Delivery(42L, 12L, "member@example.test", "test-token", 1,
                LocalDateTime.of(2026, 12, 7, 1, 0));
        when(queue.prepareNext()).thenReturn(Optional.of(delivery));
        when(properties.healthInfoDashboardUrl()).thenReturn("http://dashboard.example.test/");

        new RecoveryMailDeliveryServiceImpl(queue, ses, properties).sendNext();

        verifyNoInteractions(ses);
        verify(queue).finish(delivery, RecoveryDeliveryResult.REJECTED);
    }
}
