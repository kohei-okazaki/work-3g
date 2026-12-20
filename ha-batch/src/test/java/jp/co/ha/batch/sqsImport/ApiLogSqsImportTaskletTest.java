package jp.co.ha.batch.sqsImport;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;

import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.dto.ApiLogQueuePayload;
import jp.co.ha.common.aws.AwsProperties;
import jp.co.ha.common.aws.AwsSqsComponent;
import jp.co.ha.common.aws.AwsSqsComponent.DequeueResult;

/**
 * APIログの保存と受信確認の順序、障害時の中断を検証する。
 *
 * @version 1.0.0
 */
public class ApiLogSqsImportTaskletTest {

    /** テスト用キューの設定。 */
    private AwsProperties properties;
    /** 受信と削除の呼び出しを記録する。 */
    private AwsSqsComponent sqs;
    /** 保存結果を制御する。 */
    private ApiLogComponent apiLogComponent;
    /** 実際のキューに接続しない取込処理。 */
    private ApiLogSqsImportTasklet tasklet;
    /** 先頭の受信データ。 */
    private ApiLogQueuePayload first;
    /** 後続の受信データ。 */
    private ApiLogQueuePayload second;

    /**
     * 受信した二件を処理すると空になるキューを用意する。
     *
     * @throws Exception
     *     受信処理の設定に失敗した場合
     */
    @org.junit.jupiter.api.BeforeEach
    void prepareQueue() throws Exception {
        properties = mock();
        sqs = mock();
        apiLogComponent = mock();
        tasklet = new ApiLogSqsImportTasklet(properties, sqs, apiLogComponent);
        first = mock();
        second = mock();
        when(properties.apiLogQueueName()).thenReturn("test");
        when(sqs.pollQueueBatchWithHandle("test", ApiLogQueuePayload.class, 3, 60, 10))
                .thenReturn(List.of(new DequeueResult<>(first, "h1", "1"),
                        new DequeueResult<>(second, "h2", "2")))
                .thenReturn(List.of());
    }

    /**
     * 空のキューでは保存も削除も行わない。
     *
     * @throws Exception
     *     キューの処理に失敗した場合
     */
    @Test
    void emptyQueue() throws Exception {
        when(sqs.pollQueueBatchWithHandle("test", ApiLogQueuePayload.class, 3, 60, 10))
                .thenReturn(List.of());
        assertEquals(RepeatStatus.FINISHED, tasklet.execute(null, null));
        verifyNoInteractions(apiLogComponent);
        verify(sqs, never()).ackOne(any(), any());
    }

    /**
     * 保存した明細だけを順に削除し、空になるまで受信する。
     *
     * @throws Exception
     *     テスト対象の処理に失敗した場合
     */
    @Test
    void storesBeforeAcknowledgingEachMessage() throws Exception {
        assertEquals(RepeatStatus.FINISHED, tasklet.execute(null, null));
        var order = inOrder(apiLogComponent, sqs);
        order.verify(apiLogComponent).create(first);
        order.verify(sqs).ackOne("test", "h1");
        order.verify(apiLogComponent).create(second);
        order.verify(sqs).ackOne("test", "h2");
        order.verify(sqs).pollQueueBatchWithHandle("test", ApiLogQueuePayload.class, 3, 60, 10);
        verifyNoMoreInteractions(apiLogComponent);
    }

    /**
     * 保存に失敗した明細は削除しない。
     *
     * @throws Exception
     *     テスト対象の処理に失敗した場合
     */
    @Test
    void leavesFailedMessage() throws Exception {
        var failure = new IllegalStateException("insert");
        doThrow(failure).when(apiLogComponent).create(second);
        assertSame(failure, assertThrows(IllegalStateException.class, () -> tasklet.execute(null, null)));
        verify(sqs).ackOne("test", "h1");
        verify(sqs, never()).ackOne("test", "h2");
    }

    /**
     * 削除失敗時は後続の保存を行わない。
     *
     * @throws Exception
     *     テスト対象の処理に失敗した場合
     */
    @Test
    void stopsOnAckFailure() throws Exception {
        var failure = new IllegalStateException("ack");
        doThrow(failure).when(sqs).ackOne("test", "h1");
        assertSame(failure, assertThrows(IllegalStateException.class, () -> tasklet.execute(null, null)));
        verify(apiLogComponent).create(first);
        verifyNoMoreInteractions(apiLogComponent);
    }
}
