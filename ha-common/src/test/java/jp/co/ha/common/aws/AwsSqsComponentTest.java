package jp.co.ha.common.aws;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.net.SocketTimeoutException;
import java.util.List;
import java.util.function.Consumer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.MockedStatic;

import jp.co.ha.common.aws.AwsSqsComponent.DequeueResult;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.CommonErrorCode;

import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.SqsClientBuilder;
import software.amazon.awssdk.services.sqs.model.DeleteMessageRequest;
import software.amazon.awssdk.services.sqs.model.GetQueueUrlRequest;
import software.amazon.awssdk.services.sqs.model.GetQueueUrlResponse;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageRequest;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageResponse;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;
import software.amazon.awssdk.services.sqs.model.SqsException;

import tools.jackson.databind.json.JsonMapper;

/**
 * 標準キューの送受信と削除、障害時の例外変換を検証する。
 *
 * @version 1.0.0
 */
public class AwsSqsComponentTest {

    /** 通信を行わないクライアント。 */
    private SqsClient client;
    /** クライアント生成処理。 */
    private SqsClientBuilder builder;
    /** SDKの差し替え範囲。 */
    private MockedStatic<SqsClient> clients;

    /** テスト用キューの識別先。 */
    private static final String URL = "https://example.test/unit";
    /** 標準キューを操作する対象。 */
    private AwsSqsComponent component;

    /** SDKの生成をテストごとに差し替える。 */
    @BeforeEach
    void setUp() {
        client = mock(SqsClient.class);
        builder = mock(SqsClientBuilder.class, RETURNS_SELF);
        var settings = new AwsProperties(Region.AP_NORTHEAST_1, "unit-bucket",
                1000, 1000, 1000, 1000, false, "unit", 1000, 1000, 1000, 1000);
        component = new AwsSqsComponent(JsonMapper.builder().build(),
                settings, mock(AwsAuthComponent.class));
        clients = mockStatic(SqsClient.class);
        clients.when(SqsClient::builder).thenReturn(builder);
        when(builder.build()).thenReturn(client);
        when(client.getQueueUrl(GetQueueUrlRequest.builder().queueName("unit").build()))
                .thenReturn(GetQueueUrlResponse.builder().queueUrl(URL).build());
    }

    /** 次のテストにモックを持ち越さない。 */
    @AfterEach
    void tearDown() {
        clients.close();
    }

    /**
     * 標準キューにはFIFO専用の属性を付けない。
     *
     * @throws BaseException
     *     送信失敗時
     */
    @Test
    void sendsStandardMessage() throws BaseException {
        component.enqueue("unit", List.of(1, 2));
        verify(client).sendMessage(SendMessageRequest.builder().queueUrl(URL).messageBody("[1,2]").build());
    }

    /**
     * 受信順と削除用ハンドルを保持し、明示的な確認時だけ削除する。
     *
     * @throws BaseException
     *     キュー操作失敗時
     */
    @Test
    void receivesAndAcknowledgesSelectedMessage() throws BaseException {
        var response = ReceiveMessageResponse.builder().messages(
                Message.builder().body("7").messageId("a").receiptHandle("first").build(),
                Message.builder().body("9").messageId("b").receiptHandle("second").build()).build();
        when(client.receiveMessage(ArgumentMatchers.<Consumer<ReceiveMessageRequest.Builder>>any()))
                .thenAnswer(invocation -> {
                    Consumer<ReceiveMessageRequest.Builder> configure = invocation.getArgument(0);
                    var request = ReceiveMessageRequest.builder();
                    configure.accept(request);
                    assertEquals(ReceiveMessageRequest.builder().queueUrl(URL).waitTimeSeconds(5)
                            .visibilityTimeout(30).maxNumberOfMessages(2).build(), request.build());
                    return response;
                });
        var messages = component.pollQueueBatchWithHandle("unit", Integer.class, 5, 30, 2);
        assertEquals(List.of(new DequeueResult<>(7, "first", "a"), new DequeueResult<>(9, "second", "b")), messages);
        assertEquals(List.of(7, 9), component.pollQueueBatch("unit", Integer.class, 5, 30, 2));
        verify(client, never()).deleteMessage(any(DeleteMessageRequest.class));
        component.ackOne("unit", messages.getLast().receiptHandle());
        verify(client).deleteMessage(DeleteMessageRequest.builder().queueUrl(URL).receiptHandle("second").build());
    }

    /**
     * 空の受信応答は両形式で空リストに変換する。
     *
     * @throws BaseException
     *     受信失敗時
     */
    @Test
    void returnsEmptyBatches() throws BaseException {
        when(client.receiveMessage(ArgumentMatchers.<Consumer<ReceiveMessageRequest.Builder>>any()))
                .thenReturn(ReceiveMessageResponse.builder().build());
        assertTrue(component.pollQueueBatchWithHandle("unit", Integer.class, 0, 30, 1).isEmpty());
        assertTrue(component.pollQueueBatch("unit", Integer.class, 0, 30, 1).isEmpty());
    }

    /** 不正JSONと通信失敗では自動削除しない。 */
    @Test
    void rejectsBrokenResponses() {
        var failure = SdkClientException.create("timeout", new SocketTimeoutException());
        when(client.receiveMessage(ArgumentMatchers.<Consumer<ReceiveMessageRequest.Builder>>any()))
                .thenReturn(ReceiveMessageResponse.builder().messages(Message.builder().body("{").build()).build())
                .thenThrow(failure);
        assertEquals(CommonErrorCode.AWS_SQS_POLL_ERROR, assertThrows(BaseException.class,
                () -> component.pollQueueBatchWithHandle("unit", Integer.class, 0, 10, 1)).getErrorCode());
        var error = assertThrows(BaseException.class, () -> component.pollQueueBatch("unit", Integer.class, 0, 10, 1));
        assertEquals(CommonErrorCode.AWS_SQS_POLL_ERROR, error.getErrorCode());
        assertSame(failure, error.getCause());
        verify(client, never()).deleteMessage(any(DeleteMessageRequest.class));
    }

    /** 送信・削除とクライアント生成の障害を区別する。 */
    @Test
    void translatesQueueFailures() {
        var failure = SqsException.builder().statusCode(400).build();
        when(client.sendMessage(any(SendMessageRequest.class))).thenThrow(failure);
        when(client.deleteMessage(any(DeleteMessageRequest.class))).thenThrow(failure);
        var send = assertThrows(BaseException.class, () -> component.enqueue("unit", 1));
        assertEquals(CommonErrorCode.AWS_SQS_ENQUEUE_ERROR, send.getErrorCode());
        assertSame(failure, send.getCause());
        var ack = assertThrows(BaseException.class, () -> component.ackOne("unit", "expired"));
        assertEquals(CommonErrorCode.AWS_SQS_ACK_ERROR, ack.getErrorCode());
        assertSame(failure, ack.getCause());
        when(builder.build()).thenThrow(SdkClientException.create("offline"));
        var error = assertThrows(BaseException.class, () -> component.enqueue("unit", 1));
        assertEquals(CommonErrorCode.AWS_CLIENT_CONNECT_ERROR,
                assertInstanceOf(BaseException.class, error.getCause()).getErrorCode());
    }
}
