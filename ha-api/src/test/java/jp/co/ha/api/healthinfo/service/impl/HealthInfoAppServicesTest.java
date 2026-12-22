package jp.co.ha.api.healthinfo.service.impl;

import static org.springframework.beans.BeanUtils.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

import jp.co.ha.api.healthinfo.service.BaseAppApiService;
import jp.co.ha.api.healthinfo.service.HealthInfoReferenceApiService;
import jp.co.ha.api.healthinfo.service.HealthInfoRegistApiService;
import jp.co.ha.business.api.healthinfoapp.request.HealthInfoReferenceApiRequest;
import jp.co.ha.business.api.healthinfoapp.request.HealthInfoRegistApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoReferenceApiResponse;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.business.api.node.request.BasicHealthInfoCalcApiRequest;
import jp.co.ha.business.api.node.response.BasicHealthInfoCalcApiResponse;
import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.component.BasicHealthInfoCalcApiComponent;
import jp.co.ha.business.db.crud.BmiRangeMtSearchService;
import jp.co.ha.business.db.crud.HealthInfoSearchService;
import jp.co.ha.business.db.crud.HealthInfoWriteService;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.healthinfo.calculator.HealthMeasurementCalculator;
import jp.co.ha.business.healthinfo.service.impl.HealthApiAccessServiceImpl;
import jp.co.ha.business.healthinfo.service.impl.HealthRecordServiceImpl;
import jp.co.ha.business.healthinfo.service.impl.HealthRegistrationServiceImpl;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.db.entity.BmiRangeMt;
import jp.co.ha.db.entity.HealthInfo;

import tools.jackson.databind.json.JsonMapper;

/**
 * 健康情報APIの登録と照会で、DBとの境界とレスポンスの組み立てを検証する。
 *
 * @version 1.0.0
 */
public class HealthInfoAppServicesTest {

    /**
     * 照会で見つかった健康情報とリクエストの一般利用者情報を返すことを検証する。
     *
     * @throws BaseException
     *     照会データからレスポンスへの変換に失敗した場合
     */
    @Test
    void returnsTheSingleHealthRecordForTheDashboardUser() throws BaseException {
        HealthInfoSearchService search = mock(HealthInfoSearchService.class);
        HealthInfoReferenceApiService service =
                new HealthInfoReferenceApiServiceImpl(instantiateClass(
                        getResolvableConstructor(HealthApiAccessServiceImpl.class), null, null),
                        new HealthRecordServiceImpl(search));
        var request = new HealthInfoReferenceApiRequest();
        request.setSeqHealthInfoId(38L);
        request.setSeqUserId(21L);
        var entity = new HealthInfo();
        entity.setSeqHealthInfoId(38L);
        entity.setHeight(new BigDecimal("172.5"));
        when(search.findByHealthInfoIdAndSeqUserId(38L, 21L)).thenReturn(List.of(entity));
        var response = new HealthInfoReferenceApiResponse();

        service.execute(request, response);

        assertEquals(21L, response.getDashboardUserResponse().seqUserId());
        assertEquals(38L, response.getHealthInfo().getSeqHealthInfoId());
        assertEquals(new BigDecimal("172.5"), response.getHealthInfo().getHeight());
    }

    /**
     * 照会データが0件または複数件の場合に別々のエラーコードを返すことを検証する。
     *
     * @param resultSize
     *     検索で返る件数
     * @param expectedCode
     *     件数に対応するエラーコード
     */
    @ParameterizedTest
    @CsvSource({ "0, DB_NO_DATA", "2, MULTIPLE_DATA" })
    void rejectsNonUniqueHealthRecord(int resultSize, CommonErrorCode expectedCode) {
        HealthInfoSearchService search = mock(HealthInfoSearchService.class);
        HealthInfoReferenceApiService service =
                new HealthInfoReferenceApiServiceImpl(instantiateClass(
                        getResolvableConstructor(HealthApiAccessServiceImpl.class), null, null),
                        new HealthRecordServiceImpl(search));
        var request = new HealthInfoReferenceApiRequest();
        request.setSeqHealthInfoId(38L);
        request.setSeqUserId(21L);
        when(search.findByHealthInfoIdAndSeqUserId(38L, 21L))
                .thenReturn(java.util.Collections.nCopies(resultSize, new HealthInfo()));

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.execute(request, new HealthInfoReferenceApiResponse()));

        assertSame(expectedCode, error.getErrorCode());
    }

    /**
     * 登録時に計算結果を保存し、境界値のBMIを下限に持つ区分を選ぶことを検証する。
     *
     * @throws BaseException
     *     計算結果の取得または保存に失敗した場合
     */
    @Test
    void storesCalculationAndUsesInclusiveLowerBmiBoundary() throws BaseException {
        var calc = mock(BasicHealthInfoCalcApiComponent.class);
        var ranges = mock(BmiRangeMtSearchService.class);
        var create = mock(HealthInfoWriteService.class);
        var logs = mock(ApiLogComponent.class);
        BaseAppApiService<HealthInfoRegistApiRequest, HealthInfoRegistApiResponse> service =
                new HealthInfoRegistApiServiceImpl(instantiateClass(
                        getResolvableConstructor(HealthApiAccessServiceImpl.class), null, null),
                        new HealthRegistrationServiceImpl(logs,
                                new HealthMeasurementCalculator(ranges, calc), create));

        var request = new HealthInfoRegistApiRequest();
        request.setSeqUserId(21L);
        request.setHeight(new BigDecimal("170.0"));
        request.setWeight(new BigDecimal("72.3"));
        request.setTransactionId("existing-transaction");
        when(calc.callBasicHealthInfoCalcApi(any(), eq("existing-transaction")))
                .thenReturn(calculatedHealthInfo());
        when(ranges.findAll())
                .thenReturn(List.of(bmiRange(1L, 18, 25), bmiRange(2L, 25, 30)));
        var response = new HealthInfoRegistApiResponse();

        service.execute(request, response);

        var calculation = ArgumentCaptor.forClass(BasicHealthInfoCalcApiRequest.class);
        verify(calc).callBasicHealthInfoCalcApi(calculation.capture(),
                eq("existing-transaction"));
        assertEquals(new BigDecimal("170.0"), calculation.getValue().getHeight());
        assertEquals(new BigDecimal("72.3"), calculation.getValue().getWeight());
        var saved = ArgumentCaptor.forClass(HealthInfo.class);
        verify(create).create(saved.capture());
        assertEquals(21L, saved.getValue().getSeqUserId());
        assertEquals(2L, saved.getValue().getSeqBmiRangeMtId());
        assertFalse(saved.getValue().getDeleteFlag());
        assertEquals(new BigDecimal("63.58"), saved.getValue().getStandardWeight());
        assertEquals(21L, response.getDashboardUserResponse().seqUserId());
        assertEquals(new BigDecimal("25.0"), response.getHealthInfo().getBmi());
        verify(logs, never()).transactionId();
    }

    /**
     * 区分マスタが不足した場合はトランザクションIDを採番しつつ保存を中断することを検証する。
     *
     * @throws BaseException
     *     計算APIのモック設定に失敗した場合
     */
    @Test
    void createsTransactionIdAndRefusesToSaveWithoutMatchingBmiRange()
            throws BaseException {
        var calc = mock(BasicHealthInfoCalcApiComponent.class);
        var ranges = mock(BmiRangeMtSearchService.class);
        var create = mock(HealthInfoWriteService.class);
        var logs = mock(ApiLogComponent.class);
        HealthInfoRegistApiService service =
                new HealthInfoRegistApiServiceImpl(instantiateClass(
                        getResolvableConstructor(HealthApiAccessServiceImpl.class), null, null),
                        new HealthRegistrationServiceImpl(logs,
                                new HealthMeasurementCalculator(ranges, calc), create));
        when(logs.transactionId()).thenReturn("new-transaction");
        when(calc.callBasicHealthInfoCalcApi(any(), eq("new-transaction")))
                .thenReturn(calculatedHealthInfo());
        when(ranges.findAll()).thenReturn(List.of());
        var request = new HealthInfoRegistApiRequest();

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.execute(request, new HealthInfoRegistApiResponse()));

        assertEquals("new-transaction", request.getTransactionId());
        assertEquals(CommonErrorCode.DB_NO_DATA, error.getErrorCode());
        verifyNoInteractions(create);
    }

    /** 公開キーで一般利用者を読み書きし、内部のプロパティ名が応答に混在しないことを確認する。 */
    @Test
    void roundTripsDashboardUserWithPublishedKey() {
        var mapper = JsonMapper.builder().build();
        String json = """
                {"result":"0","user":{"seq_user_id":21}}
                """;
        var response = mapper.readValue(json, HealthInfoRegistApiResponse.class);
        assertEquals(21L, response.getDashboardUserResponse().seqUserId());
        assertEquals(mapper.readTree(json), mapper.readTree(mapper.writeValueAsString(response)));
        var reference = mapper.readValue(json, HealthInfoReferenceApiResponse.class);
        assertEquals(21L, reference.getDashboardUserResponse().seqUserId());
        assertEquals(mapper.readTree(json), mapper.readTree(mapper.writeValueAsString(reference)));
    }

    /**
     * BMIが区分境界となる外部計算結果を作る。
     *
     * @return BMIと標準体重を設定した計算結果
     */
    private BasicHealthInfoCalcApiResponse calculatedHealthInfo() {
        var info = new BasicHealthInfoCalcApiResponse.BasicHealthInfo();
        info.setBmi(new BigDecimal("25.0"));
        info.setStandardWeight(new BigDecimal("63.58"));
        var response = new BasicHealthInfoCalcApiResponse();
        response.setBasicHealthInfo(info);
        return response;
    }

    /**
     * BMI区分マスタの範囲を組み立てる。
     *
     * @param seqBmiRangeMtId
     *     BMI範囲マスタID
     * @param minimum
     *     下限BMI
     * @param maximum
     *     上限BMI
     * @return マスタの1行
     */
    private BmiRangeMt bmiRange(long seqBmiRangeMtId, int minimum, int maximum) {
        var range = new BmiRangeMt();
        range.setSeqBmiRangeMtId(seqBmiRangeMtId);
        range.setRangeMin(minimum);
        range.setRangeMax(maximum);
        return range;
    }
}
