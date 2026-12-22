package jp.co.ha.root.contents.healthinfo.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import jp.co.ha.business.api.node.request.BasicHealthInfoCalcApiRequest;
import jp.co.ha.business.api.node.response.BasicHealthInfoCalcApiResponse;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.component.BasicHealthInfoCalcApiComponent;
import jp.co.ha.business.db.crud.BmiRangeMtSearchService;
import jp.co.ha.business.db.crud.HealthInfoSearchService;
import jp.co.ha.business.db.crud.HealthInfoWriteService;
import jp.co.ha.business.exception.BusinessErrorCode;
import jp.co.ha.business.healthinfo.calculator.HealthMeasurementCalculator;
import jp.co.ha.business.healthinfo.service.impl.HealthRevisionServiceImpl;
import jp.co.ha.common.exception.ApiException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.entity.BmiRangeMt;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.root.contents.healthinfo.request.HealthInfoEditApiRequest;
import jp.co.ha.root.contents.healthinfo.service.impl.HealthInfoEditApiServiceImpl;
import jp.co.ha.root.type.RootApiResult;

/**
 * 健康情報編集APIの入力境界、所有者確認、計算結果の保存と障害時の応答を検証する。
 *
 * @version 1.0.0
 */
public class HealthInfoEditApiControllerTest {

    /** 編集対象の利用者と健康情報の組み合わせを照合するモック */
    private HealthInfoSearchService healthInfoSearchService = mock(HealthInfoSearchService.class);
    /** 計算結果の保存と、入力エラー時の書き込み抑止を確認するモック */
    private HealthInfoWriteService healthInfoWriteService = mock(HealthInfoWriteService.class);
    /** 計算API呼び出しに対応するトランザクションIDを返すモック */
    private ApiLogComponent apiLogComponent = mock(ApiLogComponent.class);
    /** 計算結果に対応するBMI区分を供給するモック */
    private BmiRangeMtSearchService bmiRangeMtSearchService = mock(
            BmiRangeMtSearchService.class);
    /** 計算APIに渡る入力と障害時の振る舞いを検証するモック */
    private BasicHealthInfoCalcApiComponent basicHealthInfoCalcApiComponent = mock(
            BasicHealthInfoCalcApiComponent.class);
    /** エラーハンドラーによる管理者向け通知を受けるモック */
    private SlackApiComponent slack = mock(SlackApiComponent.class);
    /** 直接呼び出しとMVCの両方で使用する対象コントローラー */
    private HealthInfoEditApiController controller =
            new HealthInfoEditApiController(null, slack, new HealthInfoEditApiServiceImpl(
                    new HealthRevisionServiceImpl(apiLogComponent,
                            new HealthMeasurementCalculator(bmiRangeMtSearchService,
                                    basicHealthInfoCalcApiComponent),
                            healthInfoSearchService, healthInfoWriteService)));
    /** JSONの変換を含む編集APIの入口 */
    private MockMvc mvc;

    /**
     * 永続化と外部サービスをモックに差し替え、実際のMVCバリデーターを有効にする。
     */
    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    /**
     * BMIが区分境界に一致した場合に、下限に該当する区分を保存する。
     *
     * @throws BaseException
     *     健康情報の計算または更新に失敗した場合
     */
    @Test
    void storesCalculatedHealthInfoWithLowerInclusiveBmiRange() throws BaseException {
        var existing = new HealthInfo();
        existing.setBodyFatPercentage(new BigDecimal("19.500"));
        existing.setWaistCircumference(new BigDecimal("81"));
        when(healthInfoSearchService.findByHealthInfoIdAndSeqUserId(34L, 42L)).thenReturn(java.util.List.of(existing));
        when(apiLogComponent.transactionId()).thenReturn("fixture-transaction");
        when(bmiRangeMtSearchService.findAll())
                .thenReturn(List.of(range(1L, 18, 25), range(2L, 25, 30)));
        var calculated = new BasicHealthInfoCalcApiResponse();
        var metrics = new BasicHealthInfoCalcApiResponse.BasicHealthInfo();
        metrics.setHeight(new BigDecimal("172.0"));
        metrics.setWeight(new BigDecimal("74.0"));
        metrics.setBmi(new BigDecimal("25.0"));
        metrics.setStandardWeight(new BigDecimal("65.1"));
        calculated.setBasicHealthInfo(metrics);
        when(basicHealthInfoCalcApiComponent.callBasicHealthInfoCalcApi(
                any(BasicHealthInfoCalcApiRequest.class),
                eq("fixture-transaction"))).thenReturn(calculated);
        HealthInfoEditApiRequest request = new HealthInfoEditApiRequest();
        request.setSeqUserId(42L);
        request.setHeight(new BigDecimal("172.0"));
        request.setWeight(new BigDecimal("74.0"));
        request.setWaistCircumference(null);
        request.setMuscleMass(new BigDecimal("35"));

        var response = controller.edit(34L, request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(RootApiResult.SUCCESS, response.getBody().getRootApiResult());
        var input = ArgumentCaptor.forClass(BasicHealthInfoCalcApiRequest.class);
        verify(basicHealthInfoCalcApiComponent).callBasicHealthInfoCalcApi(input.capture(),
                eq("fixture-transaction"));
        assertEquals(new BigDecimal("172.0"), input.getValue().getHeight());
        assertEquals(new BigDecimal("74.0"), input.getValue().getWeight());
        var persisted = ArgumentCaptor.forClass(HealthInfo.class);
        verify(healthInfoWriteService).update(persisted.capture());
        assertEquals(34L, persisted.getValue().getSeqHealthInfoId());
        assertEquals(42L, persisted.getValue().getSeqUserId());
        assertEquals(new BigDecimal("19.500"), persisted.getValue().getBodyFatPercentage());
        assertEquals(new BigDecimal("35"), persisted.getValue().getMuscleMass());
        assertNull(persisted.getValue().getWaistCircumference());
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
        HealthInfoEditApiRequest request = new HealthInfoEditApiRequest();
        request.setSeqUserId(42L);

        var response = controller.edit(34L, request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(RootApiResult.FAILURE, response.getBody().getRootApiResult());
        assertEquals("health_info is not found",
                response.getBody().getErrorList().getFirst().getMessage());
        verify(healthInfoSearchService).findByHealthInfoIdAndSeqUserId(34L, 42L);
        verifyNoInteractions(healthInfoWriteService, basicHealthInfoCalcApiComponent);
    }

    /**
     * 0に近い正の小数と上限内の値を、精度を保って計算APIまで渡す。
     *
     * @param height
     *     JSONで送る身長
     * @param weight
     *     JSONで送る体重
     * @throws Exception
     *     MVCリクエストの実行または計算スタブの設定に失敗した場合
     */
    @ParameterizedTest
    @CsvSource({ "0.001,999999999", "0.001,999999998.999", "999999999,0.001",
            "999999998.999,0.001" })
    void acceptsPositiveMetricsThroughInclusiveMaximum(String height, String weight)
            throws Exception {
        when(healthInfoSearchService.findByHealthInfoIdAndSeqUserId(34L, 42L)).thenReturn(java.util.List.of(new HealthInfo()));
        when(apiLogComponent.transactionId()).thenReturn("fixture-transaction");
        var result = new BasicHealthInfoCalcApiResponse();
        var metrics = new BasicHealthInfoCalcApiResponse.BasicHealthInfo();
        metrics.setBmi(new BigDecimal("22"));
        result.setBasicHealthInfo(metrics);
        when(basicHealthInfoCalcApiComponent.callBasicHealthInfoCalcApi(any(), eq("fixture-transaction")))
                .thenReturn(result);
        when(bmiRangeMtSearchService.findAll()).thenReturn(List.of(range(1L, 18, 25)));

        mvc.perform(put("/api/root/healthinfo/34")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"seq_user_id":42,"height":%s,"weight":%s}
                        """.formatted(height, weight)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value("0"));

        var input = ArgumentCaptor.forClass(BasicHealthInfoCalcApiRequest.class);
        verify(basicHealthInfoCalcApiComponent).callBasicHealthInfoCalcApi(input.capture(),
                eq("fixture-transaction"));
        assertEquals(new BigDecimal(height), input.getValue().getHeight());
        assertEquals(new BigDecimal(weight), input.getValue().getWeight());
        verify(healthInfoWriteService).update(any(HealthInfo.class));
    }

    /**
     * 範囲外、必須項目の欠落、数値型に変換できない入力を処理の開始前に拒否する。
     *
     * @param fields
     *     ユーザIDの後に追加するJSONプロパティ
     * @param message
     *     エラー配列で返す検証メッセージ
     * @throws Exception
     *     MVCリクエストの実行に失敗した場合
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            "height":-1,"weight":70 | height is positive
            "height":-0.001,"weight":70 | height is positive
            "height":0,"weight":70 | height is positive
            "height":170,"weight":-0.001 | weight is positive
            "height":170,"weight":0.000 | weight is positive
            "height":1000000000,"weight":70 | height is positive
            "height":170,"weight":999999999.001 | weight is positive
            "weight":70 | height is required
            "height":170,"weight":null | weight is required
            "height":"","weight":70 | height is required
            "height":"   ","weight":70 | height is required
            "height":"not-a-number","weight":70 | number format error. Please use numeric value.
            """)
    void rejectsInvalidMetricInputBeforeCalculationOrUpdate(String fields, String message)
            throws Exception {
        mvc.perform(put("/api/root/healthinfo/34")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"seq_user_id\":42," + fields + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.result").value("1"))
                .andExpect(jsonPath("$.errors.length()").value(1))
                .andExpect(jsonPath("$.errors[0].message").value(message));

        verifyNoInteractions(healthInfoSearchService, apiLogComponent, basicHealthInfoCalcApiComponent,
                bmiRangeMtSearchService, healthInfoWriteService);
    }

    /**
     * 計算APIの障害をHTTP 500に変換し、計算結果や途中のデータの保存を行わない。
     *
     * @throws Exception
     *     MVCリクエストの実行または計算スタブの設定に失敗した場合
     */
    @Test
    void reportsCalculationFailureWithoutPersistingHealthInfo() throws Exception {
        when(healthInfoSearchService.findByHealthInfoIdAndSeqUserId(34L, 42L)).thenReturn(java.util.List.of(new HealthInfo()));
        when(apiLogComponent.transactionId()).thenReturn("fixture-transaction");
        ApiException failure = new ApiException(BusinessErrorCode.BASIC_API_CONNECT_ERROR,
                "calculation service unavailable");
        when(basicHealthInfoCalcApiComponent.callBasicHealthInfoCalcApi(any(), eq("fixture-transaction")))
                .thenThrow(failure);

        mvc.perform(put("/api/root/healthinfo/34")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"seq_user_id":42,"height":172.0,"weight":74.0}
                        """))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.result").value("1"))
                .andExpect(jsonPath("$.errors[0].message").value("application error."));

        verify(slack).sendError(ContentType.ROOT, failure);
        verifyNoInteractions(bmiRangeMtSearchService, healthInfoWriteService);
    }

    /**
     * 境界が接するBMI区分を作る。
     *
     * @param seqBmiRangeMtId
     *     BMI範囲マスタID
     * @param min
     *     区分に含まれる下限値
     * @param max
     *     次の区分の開始値
     * @return BMI区分マスタの行
     */
    private BmiRangeMt range(long seqBmiRangeMtId, int min, int max) {
        BmiRangeMt range = new BmiRangeMt();
        range.setSeqBmiRangeMtId(seqBmiRangeMtId);
        range.setRangeMin(min);
        range.setRangeMax(max);
        return range;
    }
}
