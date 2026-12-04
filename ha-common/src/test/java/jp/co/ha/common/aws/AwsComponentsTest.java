package jp.co.ha.common.aws;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import jp.co.ha.common.aws.AwsS3Component.AwsS3Key;
import jp.co.ha.common.aws.AwsSesComponent.EmailSendResultType;
import jp.co.ha.common.aws.AwsSesComponent.MailTemplateKey;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.system.SystemProperties;
import jp.co.ha.common.system.SystemProperties.Environment;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.ProfileCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.model.ObjectCannedACL;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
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
        AwsAuthComponent auth = new AwsAuthComponent();
        ReflectionTestUtils.setField(auth, "systemProps", new SystemProperties("20", Environment.LOCAL));
        try (var local = assertInstanceOf(ProfileCredentialsProvider.class, auth.getProvider())) {
            assertNotNull(local);
        }
        ReflectionTestUtils.setField(auth, "systemProps", new SystemProperties("20", Environment.DEV));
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
        AwsS3Component component = new AwsS3Component();
        configure(component, mock(AwsAuthComponent.class));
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
        AwsSesComponent component = new AwsSesComponent();
        configure(component, auth);
        ReflectionTestUtils.setField(component, "ssm", ssm);

        assertEquals(EmailSendResultType.NOT_SEND,
                component.sendMail("unit@example.test", "通知", MailTemplateKey.HEALTHINFO_REGIST_TEMPLATE));
        verifyNoInteractions(auth, ssm);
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
        AwsSqsComponent component = new AwsSqsComponent(mapper);
        configure(component, mock(AwsAuthComponent.class));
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
        AwsSystemsManagerComponent component = new AwsSystemsManagerComponent();
        configure(component, mock(AwsAuthComponent.class));
        ReflectionTestUtils.setField(component, "systemProps", new SystemProperties("20", Environment.DEV));
        try (var clients = mockStatic(SsmClient.class)) {
            clients.when(SsmClient::builder).thenReturn(builder);
            assertEquals("configured", component.getValue("fixture", true));
        }
        verify(client).getParameter(encrypted);
    }

    /** クライアントの構築失敗を呼び出し元のエラーコードに変換することを確認する。 */
    @Test
    void translatesSdkConstructionFailure() {
        AwsSystemsManagerComponent component = new AwsSystemsManagerComponent();
        configure(component, mock(AwsAuthComponent.class));
        ReflectionTestUtils.setField(component, "systemProps", new SystemProperties("20", Environment.DEV));
        var failure = new IllegalStateException("invalid configuration");
        try (var clients = mockStatic(SsmClient.class)) {
            clients.when(SsmClient::builder).thenThrow(failure);
            var error = assertThrows(BaseException.class, () -> component.getValue("fixture"));
            assertEquals(CommonErrorCode.AWS_CLIENT_CONNECT_ERROR, error.getErrorCode());
            assertEquals(failure, error.getCause());
        }
    }

    /**
     * 実際のAWS認証を行わないテスト設定をコンポーネントに注入する。
     *
     * @param component
     *     設定を必要とするコンポーネント
     * @param auth
     *     SDKクライアントへの認証情報を差し替える依存先
     */
    private void configure(Object component, AwsAuthComponent auth) {
        AwsProperties settings = new AwsProperties(Region.AP_NORTHEAST_1, "unit-bucket",
                1000, 1000, 1000, 1000, true, "unit.fifo", 1000, 1000, 1000, 1000);
        ReflectionTestUtils.setField(component, "awsProps", settings);
        ReflectionTestUtils.setField(component, "auth", auth);
    }
}
