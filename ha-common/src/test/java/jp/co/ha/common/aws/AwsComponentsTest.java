package jp.co.ha.common.aws;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;

import freemarker.cache.StringTemplateLoader;
import freemarker.template.Configuration;
import jp.co.ha.common.aws.AwsS3Component.AwsS3Key;
import jp.co.ha.common.aws.AwsSesComponent.EmailSendResultType;
import jp.co.ha.common.aws.AwsSesComponent.MailTemplateKey;
import jp.co.ha.common.aws.AwsSesComponent.RecoveryDeliveryResult;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.system.SystemProperties;
import jp.co.ha.common.system.SystemProperties.Environment;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.ProfileCredentialsProvider;
import software.amazon.awssdk.awscore.exception.AwsErrorDetails;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.model.ObjectCannedACL;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.ses.SesClient;
import software.amazon.awssdk.services.ses.SesClientBuilder;
import software.amazon.awssdk.services.ses.model.SendEmailRequest;
import software.amazon.awssdk.services.ses.model.SendEmailResponse;
import software.amazon.awssdk.services.ses.model.SesException;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.SqsClientBuilder;
import software.amazon.awssdk.services.sqs.model.GetQueueUrlRequest;
import software.amazon.awssdk.services.sqs.model.GetQueueUrlResponse;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;
import software.amazon.awssdk.services.ssm.SsmClient;
import software.amazon.awssdk.services.ssm.SsmClientBuilder;
import software.amazon.awssdk.services.ssm.model.GetParameterRequest;
import software.amazon.awssdk.services.ssm.model.GetParameterResponse;
import software.amazon.awssdk.services.ssm.model.Parameter;
import tools.jackson.databind.json.JsonMapper;

/**
 * AWS SDKの通信境界を差し替え、サービスに渡すリクエストとローカル構成を検証する。
 *
 * @version 1.0.0
 */
public class AwsComponentsTest {

    /** 環境によって開発用とローカル用の認証情報の探索先を切り替えることを確認する。 */
    @Test
    void selectsCredentialProviderByEnvironment() {
        AwsAuthComponent auth = new AwsAuthComponent(new SystemProperties("20", Environment.LOCAL));
        try (var local = assertInstanceOf(ProfileCredentialsProvider.class, auth.getProvider())) {
            assertNotNull(local);
        }
        auth = new AwsAuthComponent(new SystemProperties("20", Environment.DEV));
        try (var dev = assertInstanceOf(DefaultCredentialsProvider.class, auth.getProvider())) {
            assertNotNull(dev);
        }
    }

    /**
     * S3へバケット名、オブジェクトキー、所有者向けのACLを渡すことを確認する。
     *
     * @throws BaseException
     *     検証中にS3のアップロード処理が失敗した場合
     */
    @Test
    void sendsS3BucketKeyAndOwnerAcl() throws BaseException {
        S3Client client = mock(S3Client.class);
        S3ClientBuilder builder = mock(S3ClientBuilder.class, RETURNS_SELF);
        when(builder.build()).thenReturn(client);
        AwsS3Component component = new AwsS3Component(settings(), mock(AwsAuthComponent.class));
        try (var clients = mockStatic(S3Client.class)) {
            clients.when(S3Client::builder).thenReturn(builder);
            component.putFile(AwsS3Key.NEWS_JSON.getValue(), "日本語");
        }

        var request = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(client).putObject(request.capture(),
                any(software.amazon.awssdk.core.sync.RequestBody.class));
        assertEquals("unit-bucket", request.getValue().bucket());
        assertEquals("news", request.getValue().key());
        assertEquals(ObjectCannedACL.BUCKET_OWNER_FULL_CONTROL, request.getValue().acl());
    }

    /**
     * スタブ設定のメール送信で、認証情報を取得せず送信省略を返すことを確認する。
     *
     * @throws BaseException
     *     検証中にSESの呼び出しが失敗した場合
     */
    @Test
    void skipsEmailInStubMode() throws BaseException {
        AwsAuthComponent auth = mock(AwsAuthComponent.class);
        AwsSystemsManagerComponent ssm = mock(AwsSystemsManagerComponent.class);
        AwsSesComponent component = new AwsSesComponent(settings(), auth, ssm,
                new Configuration(Configuration.getVersion()));

        assertEquals(EmailSendResultType.NOT_SEND,
                component.sendMail("unit@example.test", "通知", MailTemplateKey.HEALTHINFO_REGIST_TEMPLATE));
        verifyNoInteractions(auth, ssm);
    }

    /**
     * 回復リンクの宛先を登録先に限定し、SESの拒否と結果不明を区別することを確認する。
     *
     * @throws BaseException
     *     SSMのテスト設定に失敗した場合
     */
    @Test
    void sendsRecoveryMailOnlyToTheRecipientWithoutAutomaticRetries() throws BaseException {
        SesClient client = mock(SesClient.class);
        SesClientBuilder builder = mock(SesClientBuilder.class, RETURNS_SELF);
        when(builder.build()).thenReturn(client);
        when(client.sendEmail(any(SendEmailRequest.class)))
                .thenReturn(SendEmailResponse.builder().messageId("test-message").build())
                .thenThrow(SesException.builder().statusCode(429).awsErrorDetails(
                        AwsErrorDetails.builder().errorCode("ThrottlingException").build()).build())
                .thenThrow(SdkClientException.create("test connection failure"));
        var props = mock(AwsProperties.class);
        when(props.region()).thenReturn(Region.AP_NORTHEAST_1);
        when(props.sesConnnectionTimeout()).thenReturn(1000);
        when(props.sesSocketTimeout()).thenReturn(1000);
        var ssm = mock(AwsSystemsManagerComponent.class);
        when(ssm.getValue(AwsSystemsManagerComponent.KEY_SYSTEM_MAILADDRESS)).thenReturn("system@example.test");
        var templates = new StringTemplateLoader();
        templates.putTemplate(MailTemplateKey.ACCOUNT_RECOVERY_TEMPLATE.getValue(), "<p>${token}</p>");
        var configuration = new Configuration(Configuration.getVersion());
        configuration.setTemplateLoader(templates);
        var component = new AwsSesComponent(props, mock(AwsAuthComponent.class), ssm, configuration);
        var parameters = Map.of("token", "synthetic-link-token");

        try (var clients = mockStatic(SesClient.class)) {
            clients.when(SesClient::builder).thenReturn(builder);
            assertEquals(RecoveryDeliveryResult.ACCEPTED,
                    component.sendAccountRecoveryMail("member@example.test", "再設定", parameters));
            assertEquals(RecoveryDeliveryResult.RETRYABLE_REJECTION,
                    component.sendAccountRecoveryMail("member@example.test", "再設定", parameters));
            assertEquals(RecoveryDeliveryResult.UNKNOWN,
                    component.sendAccountRecoveryMail("member@example.test", "再設定", parameters));
        }

        var request = ArgumentCaptor.forClass(SendEmailRequest.class);
        verify(client, times(3)).sendEmail(request.capture());
        assertEquals("member@example.test", request.getValue().destination().toAddresses().getFirst());
        assertEquals(1, request.getValue().destination().toAddresses().size());
        assertTrue(request.getValue().destination().bccAddresses().isEmpty());
        assertTrue(request.getValue().destination().ccAddresses().isEmpty());
        var overrides = ArgumentCaptor.forClass(ClientOverrideConfiguration.class);
        verify(builder, times(3)).overrideConfiguration(overrides.capture());
        assertEquals(1, overrides.getValue().retryStrategy().orElseThrow().maxAttempts());
    }

    /**
     * FIFOキューへ送る本文がJSONになり、グループと重複排除IDを指定することを確認する。
     *
     * @throws BaseException
     *     検証中にキューへの送信が失敗した場合
     */
    @Test
    void serializesFifoQueueMessagesAndSetsDeduplication() throws BaseException {
        SqsClient client = mock(SqsClient.class);
        SqsClientBuilder builder = mock(SqsClientBuilder.class, RETURNS_SELF);
        when(builder.build()).thenReturn(client);
        String queueUrl = "https://example.test/unit.fifo";
        when(client.getQueueUrl(GetQueueUrlRequest.builder().queueName("unit.fifo").build()))
                .thenReturn(GetQueueUrlResponse.builder().queueUrl(queueUrl).build());
        JsonMapper mapper = JsonMapper.builder().build();
        AwsSqsComponent component = new AwsSqsComponent(mapper, settings(), mock(AwsAuthComponent.class));
        try (var clients = mockStatic(SqsClient.class)) {
            clients.when(SqsClient::builder).thenReturn(builder);
            component.enqueue("unit.fifo", Map.of("value", "計測"), "group");
        }

        var request = ArgumentCaptor.forClass(SendMessageRequest.class);
        verify(client).sendMessage(request.capture());
        assertEquals(queueUrl, request.getValue().queueUrl());
        assertEquals("計測", mapper.readTree(request.getValue().messageBody()).get("value").asString());
        assertEquals("group", request.getValue().messageGroupId());
        assertNotNull(UUID.fromString(request.getValue().messageDeduplicationId()));
    }

    /**
     * SSMの環境別パス、復号フラグ、パラメーター値の取り出しを確認する。
     *
     * @throws BaseException
     *     検証中にパラメーターを取得できない場合
     */
    @Test
    void appliesEnvironmentPrefixAndDecryptionOption() throws BaseException {
        SsmClient client = mock(SsmClient.class);
        SsmClientBuilder builder = mock(SsmClientBuilder.class, RETURNS_SELF);
        when(builder.build()).thenReturn(client);
        GetParameterRequest encrypted = GetParameterRequest.builder()
                .name("/dev/fixture").withDecryption(true).build();
        when(client.getParameter(encrypted)).thenReturn(GetParameterResponse.builder()
                .parameter(Parameter.builder().value("configured").build()).build());
        AwsSystemsManagerComponent component = new AwsSystemsManagerComponent(settings(), mock(AwsAuthComponent.class),
                new SystemProperties("20", Environment.DEV));
        try (var clients = mockStatic(SsmClient.class)) {
            clients.when(SsmClient::builder).thenReturn(builder);
            assertEquals("configured", component.getValue("fixture", true));
        }
        verify(client).getParameter(encrypted);
    }

    /**
     * localとdevの暗号設定3項目を、それぞれのParameter Storeのパスから取得することを確認する。
     *
     * @param environment
     *     確認する実行環境
     * @throws BaseException
     *     検証中にパラメーターを取得できない場合
     */
    @ParameterizedTest
    @EnumSource(value = Environment.class, names = { "LOCAL", "DEV" })
    void retrievesCryptSettingsFromParameterStore(Environment environment) throws BaseException {
        SsmClient client = mock(SsmClient.class);
        SsmClientBuilder builder = mock(SsmClientBuilder.class, RETURNS_SELF);
        when(builder.build()).thenReturn(client);
        var fixture = GetParameterResponse.builder()
                .parameter(Parameter.builder().value("fixture-value").build()).build();
        var component = new AwsSystemsManagerComponent(settings(), mock(AwsAuthComponent.class),
                new SystemProperties("20", environment));
        try (var clients = mockStatic(SsmClient.class)) {
            clients.when(SsmClient::builder).thenReturn(builder);
            for (String parameter : new String[] { "crypt_mode", "crypt_key", "crypt_shift" }) {
                var request = GetParameterRequest.builder()
                        .name("/" + environment.getValue() + "/" + parameter)
                        .withDecryption(true).build();
                when(client.getParameter(request)).thenReturn(fixture);
                assertEquals("fixture-value", component.getValue(parameter));
                verify(client).getParameter(request);
            }
        }
    }

    /** クライアントの構築失敗を呼び出し元のエラーコードに変換することを確認する。 */
    @Test
    void translatesSdkConstructionFailure() {
        AwsSystemsManagerComponent component = new AwsSystemsManagerComponent(settings(), mock(AwsAuthComponent.class),
                new SystemProperties("20", Environment.DEV));
        var failure = new IllegalStateException("invalid configuration");
        try (var clients = mockStatic(SsmClient.class)) {
            clients.when(SsmClient::builder).thenThrow(failure);
            var error = assertThrows(BaseException.class, () -> component.getValue("fixture"));
            assertEquals(CommonErrorCode.AWS_CLIENT_CONNECT_ERROR, error.getErrorCode());
            assertEquals(failure, error.getCause());
        }
    }

    /**
     * SDK クライアントの構成に使用する固定設定を返す。
     *
     * @return テスト用の AWS 設定
     */
    private AwsProperties settings() {
        return new AwsProperties(Region.AP_NORTHEAST_1, "unit-bucket",
                1000, 1000, 1000, 1000, true, "unit.fifo", 1000, 1000, 1000, 1000);
    }
}
