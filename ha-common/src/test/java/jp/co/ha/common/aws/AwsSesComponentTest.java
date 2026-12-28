package jp.co.ha.common.aws;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import freemarker.cache.StringTemplateLoader;
import freemarker.template.Configuration;

import jp.co.ha.common.aws.AwsSesComponent.EmailSendResultType;
import jp.co.ha.common.aws.AwsSesComponent.MailTemplateKey;
import jp.co.ha.common.aws.AwsSesComponent.RecoveryDeliveryResult;
import jp.co.ha.common.aws.AwsSesComponent.VerifyResultType;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.CommonErrorCode;

import software.amazon.awssdk.awscore.exception.AwsErrorDetails;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.ses.SesClient;
import software.amazon.awssdk.services.ses.SesClientBuilder;
import software.amazon.awssdk.services.ses.model.MailFromDomainNotVerifiedException;
import software.amazon.awssdk.services.ses.model.SendEmailRequest;
import software.amazon.awssdk.services.ses.model.SendEmailResponse;
import software.amazon.awssdk.services.ses.model.SesException;
import software.amazon.awssdk.services.ses.model.VerifyEmailIdentityRequest;
import software.amazon.awssdk.services.ses.model.VerifyEmailIdentityResponse;

/**
 * SESの宛先、本文生成、送信結果の分類を検証する。
 *
 * @version 1.0.0
 */
public class AwsSesComponentTest {

    /** 通信を行わないクライアント。 */
    private SesClient client;
    /** クライアント生成処理。 */
    private SesClientBuilder builder;
    /** SDKの差し替え範囲。 */
    private MockedStatic<SesClient> clients;

    /** 架空の送信先。 */
    private static final String TO = "member@example.test";
    /** 架空の送信元。 */
    private static final String FROM = "system@example.test";
    /** メール操作の検証対象。 */
    private AwsSesComponent ses;

    /**
     * 外部設定に依存しない送信元と本文を用意する。
     *
     * @throws BaseException
     *     設定取得失敗時
     */
    @BeforeEach
    void setUp() throws BaseException {
        client = mock(SesClient.class);
        builder = mock(SesClientBuilder.class, RETURNS_SELF);
        var settings = new AwsProperties(Region.AP_NORTHEAST_1, "unit-bucket",
                1000, 1000, 1000, 1000, false, "unit", 1000, 1000, 1000, 1000);
        var ssm = mock(AwsSystemsManagerComponent.class);
        var templates = new Configuration(Configuration.getVersion());
        ses = new AwsSesComponent(settings, mock(AwsAuthComponent.class),
                ssm, templates);
        clients = mockStatic(SesClient.class);
        clients.when(SesClient::builder).thenReturn(builder);
        when(builder.build()).thenReturn(client);
        when(ssm.getValue(AwsSystemsManagerComponent.KEY_SYSTEM_MAILADDRESS)).thenReturn(FROM);
        var loader = new StringTemplateLoader();
        loader.putTemplate(MailTemplateKey.DASHBOARD_USER_RECOVERY_TEMPLATE.getValue(), "<p>${name}</p>");
        loader.putTemplate(MailTemplateKey.REGISTRATION_TEMPLATE.getValue(), "<p>${code}</p>");
        templates.setTemplateLoader(loader);
    }

    /** 登録コードは入力アドレスだけに配信し、BCCやCCで共有しない。 */
    @Test
    void deliversRegistrationCodeOnlyToApplicant() {
        assertEquals(RecoveryDeliveryResult.ACCEPTED, ses.sendRegistrationCode(TO, "12345678"));
        var sent = org.mockito.ArgumentCaptor.forClass(SendEmailRequest.class);
        verify(client).sendEmail(sent.capture());
        assertEquals(java.util.List.of(TO), sent.getValue().destination().toAddresses());
        assertTrue(sent.getValue().destination().bccAddresses().isEmpty());
        assertTrue(sent.getValue().destination().ccAddresses().isEmpty());
        assertEquals("<p>12345678</p>", sent.getValue().message().body().html().data());
    }

    /** 次のテストにモックを持ち越さない。 */
    @AfterEach
    void tearDown() {
        clients.close();
    }

    /**
     * リクエストIDの有無で認証結果を区別する。
     *
     * @throws BaseException
     *     認証依頼失敗時
     */
    @Test
    void verifiesIdentity() throws BaseException {
        var response = mock(VerifyEmailIdentityResponse.class, RETURNS_DEEP_STUBS);
        when(response.responseMetadata().requestId()).thenReturn("", "request-id");
        when(client.verifyEmailIdentity(VerifyEmailIdentityRequest.builder().emailAddress(TO).build()))
                .thenReturn(response);
        assertEquals(VerifyResultType.of("1"), ses.verifyEmailAddress(TO));
        assertEquals(VerifyResultType.of("0"), ses.verifyEmailAddress(TO));
    }

    /**
     * 通常通知のBCCとテンプレート展開結果を確認する。
     *
     * @throws BaseException
     *     メール送信失敗時
     */
    @Test
    void sendsHtmlNotification() throws BaseException {
        when(client.sendEmail(any(SendEmailRequest.class))).thenReturn(SendEmailResponse.builder().build());
        assertEquals(EmailSendResultType.SUCCESS, ses.sendMail(TO, "通知",
                MailTemplateKey.DASHBOARD_USER_RECOVERY_TEMPLATE, Map.of("name", "テスト")));
        var request = ArgumentCaptor.forClass(SendEmailRequest.class);
        verify(client).sendEmail(request.capture());
        assertEquals(FROM, request.getValue().source());
        assertEquals(List.of(TO), request.getValue().destination().toAddresses());
        assertEquals(List.of(FROM), request.getValue().destination().bccAddresses());
        assertEquals("通知", request.getValue().message().subject().data());
        assertEquals("<p>テスト</p>", request.getValue().message().body().html().data());
        verify(client).close();
    }

    /**
     * テンプレート未指定時には送信しない。
     *
     * @param id
     *     未指定のテンプレートID
     */
    @ParameterizedTest
    @NullAndEmptySource
    void rejectsMissingTemplate(String id) {
        var error = assertThrows(BaseException.class, () -> ses.sendMail(TO, "通知", id, Map.of()));
        assertEquals(CommonErrorCode.MAIL_TEMPLATE_REQUIED_ERROR, error.getErrorCode());
        verify(client, never()).sendEmail(any(SendEmailRequest.class));
        verify(client).close();
    }

    /** 送信元ドメインの未認証を共通例外に変換する。 */
    @Test
    void translatesUnverifiedDomain() {
        var failure = MailFromDomainNotVerifiedException.builder().message("unverified").build();
        when(client.sendEmail(any(SendEmailRequest.class))).thenThrow(failure);
        var error = assertThrows(BaseException.class, () -> ses.sendMail(TO, "通知",
                MailTemplateKey.DASHBOARD_USER_RECOVERY_TEMPLATE, Map.of("name", "test")));
        assertEquals(CommonErrorCode.AWS_SES_MAIL_ADDRESS_VERRIFIED_ERROR, error.getErrorCode());
        assertSame(failure, error.getCause());
        verify(client).close();
    }

    /**
     * 送信成否が不明なタイムアウトを明示的な拒否と区別する。
     *
     * @param status
     *     HTTPステータス
     * @param code
     *     サービスのエラーコード
     * @param expected
     *     期待する配送結果
     */
    @ParameterizedTest
    @CsvSource({ "399,,UNKNOWN", "400,RequestTimeout,UNKNOWN", "400,RequestTimeoutException,UNKNOWN",
            "408,,UNKNOWN", "499,Rejected,REJECTED", "500,,UNKNOWN", "403,,REJECTED" })
    void classifiesRecoveryFailure(int status, String code, RecoveryDeliveryResult expected) {
        var failure = SesException.builder().statusCode(status);
        if (code != null) {
            failure.awsErrorDetails(AwsErrorDetails.builder().errorCode(code).build());
        }
        when(client.sendEmail(any(SendEmailRequest.class))).thenThrow(failure.build());
        assertEquals(expected, ses.sendDashboardUserRecoveryMail(TO, "通知", Map.of("name", "test")));
        verify(client).close();
    }

    /** スタブ環境では再設定用メールの配送を受理しない。 */
    @Test
    void rejectsRecoveryInStubMode() {
        var settings = mock(AwsProperties.class);
        when(settings.sesStubFlag()).thenReturn(true);
        var ssm = mock(AwsSystemsManagerComponent.class);
        var stub = new AwsSesComponent(settings, mock(AwsAuthComponent.class), ssm,
                new Configuration(Configuration.getVersion()));
        assertEquals(RecoveryDeliveryResult.REJECTED, stub.sendDashboardUserRecoveryMail(TO, "通知", Map.of()));
        verifyNoInteractions(ssm, client);
        verify(builder, never()).build();
    }

    /** テンプレート展開または接続準備の失敗は送信前に確定する。 */
    @Test
    void rejectsBeforeDelivery() {
        assertEquals(RecoveryDeliveryResult.REJECTED, ses.sendDashboardUserRecoveryMail(TO, "通知", Map.of()));
        verify(builder, never()).build();
        when(builder.build()).thenThrow(new IllegalStateException("invalid configuration"));
        assertEquals(RecoveryDeliveryResult.REJECTED,
                ses.sendDashboardUserRecoveryMail(TO, "通知", Map.of("name", "test")));
        verifyNoInteractions(client);
    }
}
