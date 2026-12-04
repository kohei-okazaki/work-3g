package jp.co.ha.root.contents.healthinfo.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import jp.co.ha.business.api.node.request.BasicHealthInfoCalcApiRequest;
import jp.co.ha.business.api.node.response.BasicHealthInfoCalcApiResponse;
import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.component.BasicHealthInfoCalcApiComponent;
import jp.co.ha.business.db.crud.read.BmiRangeMtSearchService;
import jp.co.ha.business.db.crud.read.HealthInfoSearchService;
import jp.co.ha.business.db.crud.update.HealthInfoUpdateService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.entity.BmiRangeMt;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.root.contents.healthinfo.request.HealthInfoEditApiRequest;
import jp.co.ha.root.type.RootApiResult;

/**
 * 健康情報を更新する前の所有者確認とBMI区分の境界を検証する。
 *
 * @version 1.0.0
 */
public class HealthInfoEditApiControllerTest {

    /**
     * BMIが区分境界に一致した場合に、下限に該当する区分を保存する。
     *
     * @throws BaseException
     *     健康情報の計算または更新に失敗した場合
     */
    @Test
    void storesCalculatedHealthInfoWithLowerInclusiveBmiRange() throws BaseException {
        HealthInfoSearchService search = mock(HealthInfoSearchService.class);
        when(search.countByHealthInfoIdAndSeqUserId(34L, 42L)).thenReturn(1L);
        HealthInfoUpdateService update = mock(HealthInfoUpdateService.class);
        ApiLogComponent log = mock(ApiLogComponent.class);
        when(log.transactionId()).thenReturn("fixture-transaction");
        BmiRangeMtSearchService bmiRanges = mock(BmiRangeMtSearchService.class);
        when(bmiRanges.findAll()).thenReturn(List.of(range(1L, 18, 25), range(2L, 25, 30)));
        BasicHealthInfoCalcApiComponent calculator = mock(BasicHealthInfoCalcApiComponent.class);
        var calculated = new BasicHealthInfoCalcApiResponse();
        var metrics = new BasicHealthInfoCalcApiResponse.BasicHealthInfo();
        metrics.setHeight(new BigDecimal("172.0"));
        metrics.setWeight(new BigDecimal("74.0"));
        metrics.setBmi(new BigDecimal("25.0"));
        metrics.setStandardWeight(new BigDecimal("65.1"));
        calculated.setBasicHealthInfo(metrics);
        when(calculator.callBasicHealthInfoCalcApi(any(BasicHealthInfoCalcApiRequest.class),
                eq("fixture-transaction"))).thenReturn(calculated);
        HealthInfoEditApiController controller = new HealthInfoEditApiController();
        ReflectionTestUtils.setField(controller, "healthInfoSearchService", search);
        ReflectionTestUtils.setField(controller, "healthInfoUpdateService", update);
        ReflectionTestUtils.setField(controller, "apiLogComponent", log);
        ReflectionTestUtils.setField(controller, "basicHealthInfoCalcApiComponent", calculator);
        ReflectionTestUtils.setField(controller, "bmiRangeMtSearchService", bmiRanges);
        HealthInfoEditApiRequest request = new HealthInfoEditApiRequest();
        request.setSeqUserId(42L);
        request.setHeight(new BigDecimal("172.0"));
        request.setWeight(new BigDecimal("74.0"));

        var response = controller.edit(34L, request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(RootApiResult.SUCCESS, response.getBody().getRootApiResult());
        var input = ArgumentCaptor.forClass(BasicHealthInfoCalcApiRequest.class);
        verify(calculator).callBasicHealthInfoCalcApi(input.capture(), eq("fixture-transaction"));
        assertEquals(new BigDecimal("172.0"), input.getValue().getHeight());
        assertEquals(new BigDecimal("74.0"), input.getValue().getWeight());
        var persisted = ArgumentCaptor.forClass(HealthInfo.class);
        verify(update).update(persisted.capture());
        assertEquals(34L, persisted.getValue().getSeqHealthInfoId());
        assertEquals(2L, persisted.getValue().getSeqBmiRangeMtId());
        assertEquals(new BigDecimal("25.0"), persisted.getValue().getBmi());
        assertEquals(new BigDecimal("65.1"), persisted.getValue().getStandardWeight());
    }

    /**
     * 指定した利用者のデータが存在しない場合は計算と保存を行わない。
     *
     * @throws BaseException
     *     健康情報の更新に失敗した場合
     */
    @Test
    void rejectsHealthInfoWithoutMatchingOwner() throws BaseException {
        HealthInfoSearchService search = mock(HealthInfoSearchService.class);
        HealthInfoUpdateService update = mock(HealthInfoUpdateService.class);
        BasicHealthInfoCalcApiComponent calculator = mock(BasicHealthInfoCalcApiComponent.class);
        HealthInfoEditApiController controller = new HealthInfoEditApiController();
        ReflectionTestUtils.setField(controller, "healthInfoSearchService", search);
        ReflectionTestUtils.setField(controller, "healthInfoUpdateService", update);
        ReflectionTestUtils.setField(controller, "basicHealthInfoCalcApiComponent", calculator);
        HealthInfoEditApiRequest request = new HealthInfoEditApiRequest();
        request.setSeqUserId(42L);

        var response = controller.edit(34L, request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(RootApiResult.FAILURE, response.getBody().getRootApiResult());
        assertEquals("health_info is not found",
                response.getBody().getErrorList().getFirst().getMessage());
        verify(search).countByHealthInfoIdAndSeqUserId(34L, 42L);
        verifyNoInteractions(update, calculator);
    }

    /**
     * 境界が接するBMI区分を作る。
     *
     * @param id
     *     BMI区分ID
     * @param min
     *     区分に含まれる下限値
     * @param max
     *     次の区分の開始値
     * @return BMI区分マスタの行
     */
    private BmiRangeMt range(long id, int min, int max) {
        BmiRangeMt range = new BmiRangeMt();
        range.setSeqBmiRangeMtId(id);
        range.setRangeMin(min);
        range.setRangeMax(max);
        return range;
    }
}
