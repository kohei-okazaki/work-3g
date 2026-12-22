package jp.co.ha.dashboard.healthinfo.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.beans.BeanUtils.*;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;

import jp.co.ha.business.api.healthinfoapp.HealthInfoRegistApi;
import jp.co.ha.business.api.healthinfoapp.request.HealthInfoRegistApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.ErrorInfo;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.ResultType;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.dto.ApiLogQueuePayload;
import jp.co.ha.business.exception.BusinessErrorCode;
import jp.co.ha.business.healthinfo.dto.HealthInfoDto;
import jp.co.ha.business.healthinfo.service.impl.HealthSubmissionServiceImpl;
import jp.co.ha.business.io.file.properties.HealthInfoProperties;
import jp.co.ha.business.healthinfo.service.HealthApiKeyService;
import jp.co.ha.common.exception.ApiException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.web.api.ApiConnectInfo;
import jp.co.ha.dashboard.healthinfo.dto.HealthInfoCsvUploadModel;
import jp.co.ha.dashboard.healthinfo.service.impl.HealthInfoFileRegistServiceImpl;
import jp.co.ha.dashboard.healthinfo.service.impl.HealthInfoRegistServiceImpl;

/**
 * 単票と一括の登録要求、通信ログ、失敗応答の扱いを外部通信なしで検証する。
 *
 * @version 1.0.0
 */
@ExtendWith(MockitoExtension.class)
public class HealthInfoRegistrationServiceTest {

    /** 登録先の一時キー発行 */
    @Mock
    private HealthApiKeyService healthApiKeyService;
    /** 健康情報登録API */
    @Mock
    private HealthInfoRegistApi api;
    /** 通信ログの組み立てと送信先 */
    @Mock
    private ApiLogComponent apiLogComponent;
    /** 登録完了通知の送信先 */
    @Mock
    private HealthInfoMailService healthInfoMailService;
    /** 登録APIの接続先設定 */
    @Mock
    private HealthInfoProperties properties;
    /** 単票登録の検証対象 */
    private HealthInfoRegistService healthInfoRegistService;
    /** CSV登録の検証対象 */
    private HealthInfoFileRegistService healthInfoFileRegistService;

    /** 単票とCSVの登録サービスで外部連携先を共有する。 */
    @BeforeEach
    void setUp() {
        var healthSubmissionService = new HealthSubmissionServiceImpl(
                healthApiKeyService, apiLogComponent, api, properties);
        healthInfoRegistService = instantiateClass(
                getResolvableConstructor(HealthInfoRegistServiceImpl.class),
                healthInfoMailService, null, healthSubmissionService, null, null, null);
        healthInfoFileRegistService = instantiateClass(
                getResolvableConstructor(HealthInfoFileRegistServiceImpl.class),
                healthSubmissionService, null, null, null);
    }

    /**
     * 本人の接続情報とトランザクションIDで登録し、成功・失敗の両方で同じ取引のログを送る。
     *
     * @param result
     *     API登録結果
     * @throws BaseException
     *     登録処理に失敗した場合
     */
    @ParameterizedTest
    @EnumSource(ResultType.class)
    void logsTheSingleRequestBeforeHandlingItsResult(ResultType result) throws BaseException {
        prepareOwner();
        var input = new HealthInfoDto(new BigDecimal("170.5"), new BigDecimal("65.2"));
        var response = new HealthInfoRegistApiResponse();
        response.setResultType(result);
        var payload = mock(ApiLogQueuePayload.class);
        when(apiLogComponent.transactionId()).thenReturn("tx1");
        when(api.callApi(any(), any())).thenReturn(response);
        when(apiLogComponent.getPayload4AppApi(same(api), any(), any(), same(response), eq("tx1"))).thenReturn(payload);

        if (result == ResultType.SUCCESS) {
            assertSame(response, healthInfoRegistService.regist(input, 42L));
            healthInfoRegistService.sendHealthInfoMail(response);
            verify(healthInfoMailService).sendHealthInfoMail(response);
        } else {
            var error = new ErrorInfo();
            error.setDetail("登録失敗");
            response.setErrorInfo(error);
            var failure = assertThrows(ApiException.class, () -> healthInfoRegistService.regist(input, 42L));
            assertEquals(BusinessErrorCode.HEALTH_INFO_REGIST_API_CONNECT_ERROR, failure.getErrorCode());
            assertEquals("登録失敗", failure.getDetail());
            verifyNoInteractions(healthInfoMailService);
        }

        var request = ArgumentCaptor.forClass(HealthInfoRegistApiRequest.class);
        var connection = ArgumentCaptor.forClass(ApiConnectInfo.class);
        var order = inOrder(api, apiLogComponent);
        order.verify(api).callApi(request.capture(), connection.capture());
        assertEquals(input.height(), request.getValue().getHeight());
        assertEquals(input.weight(), request.getValue().getWeight());
        assertEquals("tx1", request.getValue().getTransactionId());
        assertOwner(connection.getValue());
        order.verify(apiLogComponent).getPayload4AppApi(api, connection.getValue(),
                request.getValue(), response, "tx1");
        order.verify(apiLogComponent).registQueue(payload);
    }

    /**
     * 先頭行の失敗後も残りを別取引として登録し、後続の成功で失敗を上書きしない。
     *
     * @param firstResult
     *     先頭行の登録結果
     * @throws BaseException
     *     一括登録に失敗した場合
     */
    @ParameterizedTest
    @EnumSource(ResultType.class)
    void registersEveryRowAndPreservesAnEarlierFailure(ResultType firstResult) throws BaseException {
        prepareOwner();
        var first = new HealthInfoCsvUploadModel();
        first.setHeight("170.5");
        first.setWeight("65");
        var second = new HealthInfoCsvUploadModel();
        second.setHeight("171");
        second.setWeight("64.5");
        second.setBodyFatPercentage("20.125");
        second.setWaistCircumference("78");
        var response = new HealthInfoRegistApiResponse();
        response.setResultType(firstResult);
        var success = new HealthInfoRegistApiResponse();
        when(api.callApi(any(), any())).thenReturn(response, success);
        when(apiLogComponent.transactionId()).thenReturn("tx1", "tx2");
        var firstLog = mock(ApiLogQueuePayload.class);
        var secondLog = mock(ApiLogQueuePayload.class);
        when(apiLogComponent.getPayload4AppApi(same(api), any(), any(), same(response), eq("tx1")))
                .thenReturn(firstLog);
        when(apiLogComponent.getPayload4AppApi(same(api), any(), any(), same(success), eq("tx2")))
                .thenReturn(secondLog);

        var result = healthInfoFileRegistService.regist(List.of(first, second), 42L);
        assertEquals(firstResult == ResultType.SUCCESS, result.allSucceeded());
        assertEquals(firstResult == ResultType.SUCCESS ? 2 : 1, result.successCount());
        assertEquals(firstResult == ResultType.SUCCESS ? 0 : 1, result.failureCount());

        verify(healthApiKeyService, times(2)).issueRegistration(42L);
        var request = ArgumentCaptor.forClass(HealthInfoRegistApiRequest.class);
        var connection = ArgumentCaptor.forClass(ApiConnectInfo.class);
        verify(api, times(2)).callApi(request.capture(), connection.capture());
        connection.getAllValues().forEach(this::assertOwner);
        var requests = request.getAllValues();
        assertEquals(List.of("tx1", "tx2"), requests.stream().map(HealthInfoRegistApiRequest::getTransactionId).toList());
        assertEquals(new BigDecimal("170.5"), requests.getFirst().getHeight());
        assertEquals(new BigDecimal("65"), requests.getFirst().getWeight());
        assertEquals(new BigDecimal("171"), requests.getLast().getHeight());
        assertEquals(new BigDecimal("64.5"), requests.getLast().getWeight());
        assertNull(requests.getFirst().getBodyFatPercentage());
        assertNull(requests.getLast().getMuscleMass());
        assertEquals(new BigDecimal("20.125"), requests.getLast().getBodyFatPercentage());
        assertEquals(new BigDecimal("78"), requests.getLast().getWaistCircumference());
        var order = inOrder(apiLogComponent);
        order.verify(apiLogComponent).registQueue(firstLog);
        order.verify(apiLogComponent).registQueue(secondLog);
    }

    /**
     * 利用者検索のDB障害を呼び出し元に伝播し、外部に送信しない。
     *
     * @throws BaseException
     *     利用者検索の準備に失敗した場合
     */
    @Test
    void stopsBeforeCallingApiOnDatabaseFailure() throws BaseException {
        var failure = new DataAccessResourceFailureException("offline");
        when(healthApiKeyService.issueRegistration(42L)).thenThrow(failure);
        var input = new HealthInfoDto(BigDecimal.TEN, BigDecimal.ONE);
        assertSame(failure, assertThrows(DataAccessResourceFailureException.class,
                () -> healthInfoRegistService.regist(input, 42L)));
        assertSame(failure, assertThrows(DataAccessResourceFailureException.class,
                () -> healthInfoFileRegistService.regist(List.of(new HealthInfoCsvUploadModel()), 42L)));
        verifyNoInteractions(api, apiLogComponent, healthInfoMailService);
    }

    /**
     * 本人専用の架空の接続情報を用意する。
     *
     * @throws BaseException
     *     検索の準備に失敗した場合
     */
    private void prepareOwner() throws BaseException {
        when(healthApiKeyService.issueRegistration(42L)).thenReturn("test-only");
        when(properties.healthInfoApiUrl()).thenReturn("https://example.test/");
    }

    /**
     * 本人の登録URLと認証用ヘッダーを確認する。
     *
     * @param connection
     *     API呼び出し時の接続情報
     */
    private void assertOwner(ApiConnectInfo connection) {
        assertEquals("https://example.test/42/healthinfo", connection.getUrlSupplier().get());
        assertEquals("test-only", connection.getHeaderMap().get(ApiConnectInfo.X_API_KEY));
    }
}
