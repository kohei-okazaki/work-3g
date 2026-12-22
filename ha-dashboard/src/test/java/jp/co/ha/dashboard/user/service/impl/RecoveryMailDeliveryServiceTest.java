package jp.co.ha.dashboard.user.service.impl;

import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import jp.co.ha.business.io.file.properties.HealthInfoProperties;
import jp.co.ha.business.recovery.service.RecoveryMailQueueService;
import jp.co.ha.business.recovery.service.RecoveryMailQueueService.Delivery;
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
        when(ses.sendDashboardUserRecoveryMail(eq("member@example.test"), anyString(), eq(body)))
                .thenReturn(RecoveryDeliveryResult.UNKNOWN);

        new RecoveryMailDeliveryServiceImpl(queue, ses, properties).sendNext();

        verify(ses).sendDashboardUserRecoveryMail(eq("member@example.test"), eq("パスワード再設定20261207"), eq(body));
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

    /**
     * リンク先が未設定・不正、または利用者情報・クエリ・フラグメントを含む場合は送信しない。
     *
     * @param baseUrl
     *     回復メールの起点URL
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { " ", "https:/missing-host", "https://invalid host/",
            "https://guest@example.test/", "https://example.test/?q=1", "https://example.test/#top" })
    void rejectsUnsafeLinkOrigins(String baseUrl) {
        var queue = mock(RecoveryMailQueueService.class);
        var ses = mock(AwsSesComponent.class);
        var properties = mock(HealthInfoProperties.class);
        var delivery = new Delivery(42L, 12L, "member@example.test", "test-token", 1,
                LocalDateTime.of(2026, 12, 7, 1, 0));
        when(queue.prepareNext()).thenReturn(Optional.of(delivery));
        when(properties.healthInfoDashboardUrl()).thenReturn(baseUrl);

        new RecoveryMailDeliveryServiceImpl(queue, ses, properties).sendNext();

        verifyNoInteractions(ses);
        verify(queue).finish(delivery, RecoveryDeliveryResult.REJECTED);
    }

    /**
     * 送信結果をそのままキューへ返し、拒否や結果不明でも同じ依頼を直接再送しない。
     *
     * @param result
     *     送信先からの応答
     */
    @ParameterizedTest
    @EnumSource(RecoveryDeliveryResult.class)
    void delegatesRetryDecisionsToTheQueue(RecoveryDeliveryResult result) {
        var queue = mock(RecoveryMailQueueService.class);
        var ses = mock(AwsSesComponent.class);
        var properties = mock(HealthInfoProperties.class);
        var delivery = new Delivery(42L, 12L, "member@example.test", "test-token", 1,
                LocalDateTime.of(2026, 12, 7, 1, 0));
        when(queue.prepareNext()).thenReturn(Optional.of(delivery));
        when(properties.healthInfoDashboardUrl()).thenReturn("https://example.test/");
        var body = Map.of("url", "https://example.test/", "seq_user_id", "12", "token", "test-token");
        when(ses.sendDashboardUserRecoveryMail(delivery.address(), "パスワード再設定20261207", body)).thenReturn(result);

        new RecoveryMailDeliveryServiceImpl(queue, ses, properties).sendNext();

        var order = inOrder(queue, ses);
        order.verify(queue).prepareNext();
        order.verify(ses).sendDashboardUserRecoveryMail(delivery.address(), "パスワード再設定20261207", body);
        order.verify(queue).finish(delivery, result);
        verifyNoMoreInteractions(queue, ses);
    }

    /** キュー障害や空のキューで送信を行わず、次の定期実行でも取得と期限切れ処理を継続する。 */
    @Test
    void continuesPollingAndCleaningAfterQueueFailures() {
        var queue = mock(RecoveryMailQueueService.class);
        var ses = mock(AwsSesComponent.class);
        var properties = mock(HealthInfoProperties.class);
        var worker = new RecoveryMailDeliveryServiceImpl(queue, ses, properties);
        when(queue.prepareNext()).thenThrow(new IllegalStateException("offline")).thenReturn(Optional.empty());
        when(queue.cleanExpired()).thenThrow(new IllegalStateException("offline")).thenReturn(1, 0);

        worker.sendNext();
        worker.sendNext();
        worker.cleanExpired();
        worker.cleanExpired();
        worker.cleanExpired();

        verify(queue, times(2)).prepareNext();
        verify(queue, times(3)).cleanExpired();
        verifyNoMoreInteractions(queue);
        verifyNoInteractions(ses, properties);
    }
}
