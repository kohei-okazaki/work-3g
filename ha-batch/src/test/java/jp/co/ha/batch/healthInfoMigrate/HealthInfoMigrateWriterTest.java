package jp.co.ha.batch.healthInfoMigrate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.batch.infrastructure.item.Chunk;

import jp.co.ha.business.api.track.HealthInfoMigrateApi;
import jp.co.ha.business.api.track.request.HealthInfoMigrateApiRequest;
import jp.co.ha.business.api.track.response.BaseTrackApiResponse.TrackApiResult;
import jp.co.ha.business.api.track.response.HealthInfoMigrateApiResponse;
import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.dto.ApiLogQueuePayload;
import jp.co.ha.business.io.file.properties.HealthInfoProperties;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 移行先と通信ログの対応、外部連携の失敗時の中断を検証する。
 *
 * @version 1.0.0
 */
public class HealthInfoMigrateWriterTest {

    /** 移行先の設定。 */
    private HealthInfoProperties properties;
    /** 通信ログの送信先。 */
    private ApiLogComponent apiLogComponent;
    /** 移行先APIの代替。 */
    private HealthInfoMigrateApi api;
    /** 外部通信を分離した移行処理。 */
    private HealthInfoMigrateWriter writer;

    /** テストごとに外部依存と実行状態を初期化する。 */
    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        properties = mock();
        apiLogComponent = mock();
        api = mock();
        writer = new HealthInfoMigrateWriter(properties, apiLogComponent, api);
    }

    /**
     * 同じチャンクではトランザクションIDを共有し、各応答に対応するログを送る。
     *
     * @throws Exception
     *     テスト対象の処理に失敗した場合
     */
    @Test
    void sendsEachRequest() throws Exception {
        var first = new HealthInfoMigrateApiRequest();
        var second = new HealthInfoMigrateApiRequest();
        HealthInfoMigrateApiResponse response = mock();
        when(response.getResult()).thenReturn(TrackApiResult.SUCCESS);
        ApiLogQueuePayload payload = mock();
        when(properties.trackApiUrl()).thenReturn("https://example.invalid/");
        when(apiLogComponent.transactionId()).thenReturn("tx");
        when(api.callApi(any(), any())).thenReturn(response);
        when(apiLogComponent.getPayload4TrackApi(eq(api), any(), any(), eq(response), eq("tx"))).thenReturn(payload);
        writer.write(Chunk.of(first, second));
        var target = ArgumentCaptor.forClass(ApiConnectInfo.class);
        var order = inOrder(api, apiLogComponent);
        order.verify(api).callApi(same(first), target.capture());
        order.verify(apiLogComponent).registQueue(payload);
        order.verify(api).callApi(same(second), target.capture());
        order.verify(apiLogComponent).registQueue(payload);
        verify(apiLogComponent).transactionId();
        for (var info : target.getAllValues()) {
            assertEquals("https://example.invalid/healthinfo/", info.getUrlSupplier().get());
        }
    }

    /** 連携先で拒否された場合は通信記録を送り、後続処理を中止する。 */
    @Test
    void stopsAfterRejectedRequest() {
        var first = new HealthInfoMigrateApiRequest();
        var response = new HealthInfoMigrateApiResponse();
        response.setResult(TrackApiResult.FAILURE);
        when(api.callApi(any(), any())).thenReturn(response);
        var chunk = Chunk.of(first, new HealthInfoMigrateApiRequest());
        assertThrows(IllegalStateException.class, () -> writer.write(chunk));
        verify(api).callApi(same(first), any());
        verifyNoMoreInteractions(api);
    }

    /**
     * キュー登録失敗時は送信済みのAPIを再試行せず後続も処理しない。
     *
     * @throws Exception
     *     テスト対象の処理に失敗した場合
     */
    @Test
    void queueFailure() throws Exception {
        var first = new HealthInfoMigrateApiRequest();
        ApiLogQueuePayload payload = mock();
        when(apiLogComponent.getPayload4TrackApi(any(), any(), any(), any(), any())).thenReturn(payload);
        var failure = new IllegalStateException("SQS");
        doThrow(failure).when(apiLogComponent).registQueue(payload);
        var chunk = Chunk.of(first, new HealthInfoMigrateApiRequest());
        assertSame(failure, assertThrows(IllegalStateException.class, () -> writer.write(chunk)));
        verify(api).callApi(same(first), any());
        verifyNoMoreInteractions(api);
    }
}
