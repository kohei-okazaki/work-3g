package jp.co.ha.business.healthinfo.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import jp.co.ha.business.api.healthinfoapp.HealthInfoRegistApi;
import jp.co.ha.business.api.healthinfoapp.request.HealthInfoRegistApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.ResultType;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.healthinfo.dto.HealthInfoDto;
import jp.co.ha.business.io.file.properties.HealthInfoProperties;
import jp.co.ha.business.healthinfo.service.HealthApiKeyService;
import jp.co.ha.common.exception.ApiException;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 単票・一括登録と通信ログの回帰テスト。
 *
 * @version 1.0.0
 */
public class HealthSubmissionServiceTest {

    /**
     * 不成功の明細も記録してから次の明細を処理する。
     *
     * @throws Exception
     *     業務処理に失敗した場合
     */
    @Test
    void tracksEveryRowEvenAfterFailure() throws Exception {
        var logs = mock(ApiLogComponent.class);
        var client = mock(HealthInfoRegistApi.class);
        var users = mock(HealthApiKeyService.class);
        var properties = mock(HealthInfoProperties.class);
        var service = new HealthSubmissionServiceImpl(users, logs, client, properties);
        when(users.issueRegistration(4L)).thenReturn("first", "second", "third", "fourth");
        when(properties.healthInfoApiUrl()).thenReturn("https://example.test/");
        var failure = new HealthInfoRegistApiResponse();
        failure.setResultType(ResultType.FAILURE);
        var error = new BaseAppApiResponse.ErrorInfo();
        error.setDetail("登録失敗");
        failure.setErrorInfo(error);
        var success = new HealthInfoRegistApiResponse();
        when(client.callApi(any(), any())).thenReturn(failure, success, failure, success);
        when(logs.transactionId()).thenReturn("one", "two", "three", "four");
        var first = new HealthInfoRegistApiRequest();
        var second = new HealthInfoRegistApiRequest();
        assertEquals(1, service.submitAll(() -> List.of(first, second), 4L));
        verify(users, times(2)).issueRegistration(4L);
        assertEquals("one", first.getTransactionId());
        assertEquals("two", second.getTransactionId());
        var data = new HealthInfoDto(new BigDecimal("170"), new BigDecimal("60"));
        assertThrows(ApiException.class, () -> service.submit(data, 4L));
        assertSame(success, service.submit(data, 4L));
        var connection = ArgumentCaptor.forClass(ApiConnectInfo.class);
        verify(client, times(4)).callApi(any(), connection.capture());
        assertEquals("https://example.test/4/healthinfo", connection.getValue().getUrlSupplier().get());
        assertEquals(4, connection.getAllValues().stream()
                .map(info -> info.getHeaderMap().get(ApiConnectInfo.X_API_KEY)).distinct().count());
        verify(logs, times(4)).registQueue(any());
    }

}
