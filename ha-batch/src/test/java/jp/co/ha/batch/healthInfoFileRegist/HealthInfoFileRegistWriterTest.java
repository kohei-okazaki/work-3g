package jp.co.ha.batch.healthInfoFileRegist;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.batch.infrastructure.item.Chunk;

import jp.co.ha.business.api.healthinfoapp.HealthInfoRegistApi;
import jp.co.ha.business.api.healthinfoapp.request.HealthInfoRegistApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.dto.ApiLogQueuePayload;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.io.file.properties.HealthInfoProperties;
import jp.co.ha.business.healthinfo.service.HealthApiKeyService;
import jp.co.ha.common.util.StringUtil;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * ファイル登録時のユーザ照合、API呼び出し、登録結果の通知を検証する。
 *
 * @version 1.0.0
 */
public class HealthInfoFileRegistWriterTest {

    /** 登録APIへの送信を記録する。 */
    private HealthInfoRegistApi api;
    /** 一時キー発行結果を制御する。 */
    private HealthApiKeyService healthApiKeyService;
    /** 登録先の設定。 */
    private HealthInfoProperties properties;
    /** 通信ログの送信先。 */
    private ApiLogComponent apiLogComponent;
    /** 登録結果の通知先。 */
    private SlackApiComponent slack;
    /** 外部通信を分離した登録処理。 */
    private HealthInfoFileRegistWriter writer;

    /** テストごとに外部依存と実行状態を初期化する。 */
    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        api = mock();
        healthApiKeyService = mock();
        properties = mock();
        apiLogComponent = mock();
        slack = mock();
        writer = new HealthInfoFileRegistWriter(api, healthApiKeyService,
                properties, apiLogComponent, slack);
    }

    /**
     * 応答のない明細もログに残し、取得できたIDだけを登録順に一度通知する。
     *
     * @throws Exception
     *     テスト対象の処理に失敗した場合
     */
    @Test
    void registeredIds() throws Exception {
        var request = new HealthInfoRegistApiRequest();
        request.setSeqUserId(7L);
        request.setTransactionId("tx");
        when(healthApiKeyService.issueRegistration(7L)).thenReturn("one", "two", "three", "four");
        when(properties.healthInfoApiUrl()).thenReturn("https://example.invalid/");
        when(api.callApi(eq(request), any())).thenReturn(response(31), null,
                new HealthInfoRegistApiResponse(), response(42));
        ApiLogQueuePayload payload = mock();
        when(apiLogComponent.getPayload4AppApi(eq(api), any(), eq(request), any(), eq("tx"))).thenReturn(payload);
        writer.write(Chunk.of(request, request));
        writer.write(Chunk.of(request, request));
        var connection = ArgumentCaptor.forClass(ApiConnectInfo.class);
        verify(api, times(4)).callApi(eq(request), connection.capture());
        assertEquals("https://example.invalid/7/healthinfo", connection.getValue().getUrlSupplier().get());
        assertEquals(4, connection.getAllValues().stream()
                .map(info -> info.getHeaderMap().get(ApiConnectInfo.X_API_KEY)).distinct().count());
        verify(apiLogComponent, times(4)).registQueue(payload);
        verifyNoInteractions(slack);
        StepExecution step = mock();
        when(step.getExitStatus()).thenReturn(ExitStatus.COMPLETED);
        assertSame(ExitStatus.COMPLETED, writer.afterStep(step));
        verify(slack).send(SlackApiComponent.ContentType.BATCH, "31" + StringUtil.NEW_LINE + "42");
        verifyNoMoreInteractions(slack);
    }

    /**
     * 空チャンクでは照会・登録・通知を行わない。
     *
     * @throws Exception
     *     テスト対象の処理に失敗した場合
     */
    @Test
    void emptyChunk() throws Exception {
        writer.write(new Chunk<>());
        StepExecution step = mock();
        when(step.getExitStatus()).thenReturn(ExitStatus.COMPLETED);
        assertSame(ExitStatus.COMPLETED, writer.afterStep(step));
        verifyNoInteractions(healthApiKeyService, api, apiLogComponent, slack);
    }

    /**
     * ユーザ未登録時は送信前に業務例外で中断する。
     *
     * @throws Exception
     *     テスト対象の処理に失敗した場合
     */
    @Test
    void missingUser() throws Exception {
        var request = new HealthInfoRegistApiRequest();
        request.setSeqUserId(9L);
        when(healthApiKeyService.issueRegistration(9L)).thenThrow(
                new BusinessException(jp.co.ha.common.exception.CommonErrorCode.DB_NO_DATA, "利用者なし"));
        var chunk = Chunk.of(request);
        var error = assertThrows(BusinessException.class, () -> writer.write(chunk));
        assertEquals(jp.co.ha.common.exception.CommonErrorCode.DB_NO_DATA, error.getErrorCode());
        verifyNoInteractions(api, apiLogComponent, slack);
    }

    /**
     * 登録された健康情報IDを含む応答を用意する。
     *
     * @param seqHealthInfoId
     *     健康情報ID
     * @return 登録APIの応答
     */
    private HealthInfoRegistApiResponse response(long seqHealthInfoId) {
        var response = new HealthInfoRegistApiResponse();
        var detail = new HealthInfoRegistApiResponse.HealthInfo();
        detail.setSeqHealthInfoId(seqHealthInfoId);
        response.setHealthInfo(detail);
        return response;
    }
}
