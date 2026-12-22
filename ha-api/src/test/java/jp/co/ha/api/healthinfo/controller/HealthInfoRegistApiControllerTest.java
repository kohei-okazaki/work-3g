package jp.co.ha.api.healthinfo.controller;

import static org.springframework.beans.BeanUtils.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.math.BigDecimal;
import java.util.HexFormat;
import java.util.Optional;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import jp.co.ha.api.exception.RestApiExceptionHandler;
import jp.co.ha.api.healthinfo.service.HealthInfoRegistApiService;
import jp.co.ha.api.healthinfo.service.impl.HealthInfoRegistApiServiceImpl;
import jp.co.ha.business.api.healthinfoapp.request.HealthInfoRegistApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.component.BasicHealthInfoCalcApiComponent;
import jp.co.ha.business.db.crud.HealthInfoWriteService;
import jp.co.ha.business.exception.ApiErrorCode;
import jp.co.ha.business.healthinfo.calculator.HealthMeasurementCalculator;
import jp.co.ha.business.healthinfo.service.impl.HealthApiAccessServiceImpl;
import jp.co.ha.business.healthinfo.service.impl.HealthRegistrationServiceImpl;
import jp.co.ha.business.user.service.DashboardUserService;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.db.entity.DashboardUserInfo;
import jp.co.ha.db.mapper.HealthApiKeyMapper;
import jp.co.ha.business.healthinfo.service.impl.HealthApiKeyDigest;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 健康情報登録 API の JSON、登録サービスに渡す入力と認証エラー時の応答を検証する。
 *
 * @version 1.0.0
 */
public class HealthInfoRegistApiControllerTest {

    /** 登録リクエストの Api-Key ヘッダーに設定する検証用の固定値 */
    private static final String API_KEY = "0123456789abcdef".repeat(4);

    /** このテストの検証に使うファクトリー。 */
    private ValidatorFactory validatorFactory = Validation.buildDefaultValidatorFactory();
    /** MVC の JSON 変換とリクエストモデルの直列化に共用するマッパー */
    private final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

    /** テスト実行後にバリデーションのリソースを解放する。 */
    @AfterEach
    void closeValidatorFactory() {
        validatorFactory.close();
    }

    /**
     * テストモードを省略しても、整数部や小数部を丸めずに計測値と利用者の識別情報を渡す。
     *
     * @param height
     *     JSONの身長
     * @param weight
     *     JSONの体重
     * @throws Exception
     *     MVC によるリクエストの実行やリクエスト検証に失敗した場合
     */
    @ParameterizedTest
    @CsvSource({
            "170.5, 65.2",
            "0, 0.000001",
            "12345678901234567890, 65.12345678901234567890",
            "170.0000, 0"
    })
    void acceptsHeightAndWeightWithoutTestMode(String height, String weight) throws Exception {
        HealthInfoRegistApiService service = mock(HealthInfoRegistApiService.class);
        HealthInfoRegistApiController controller = new HealthInfoRegistApiController(
                new BeanValidator(validatorFactory.getValidator()),
                service);

        MockMvc mvc = MockMvcBuilders.standaloneSetup(controller)
                .setMessageConverters(new JacksonJsonHttpMessageConverter(JSON_MAPPER))
                .build();

        mvc.perform(post("/api/{seq_user_id}/healthinfo", 1L)
                .header("Api-Key", API_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"height": %s, "weight": %s}
                        """.formatted(height, weight)))
                .andExpect(status().isOk())
                .andExpect(
                        content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.result").isString())
                .andExpect(jsonPath("$.result").value("0"));

        ArgumentCaptor<HealthInfoRegistApiRequest> requestCaptor = ArgumentCaptor
                .forClass(HealthInfoRegistApiRequest.class);
        InOrder serviceCalls = inOrder(service);
        serviceCalls.verify(service).checkRequest(requestCaptor.capture());
        serviceCalls.verify(service).execute(same(requestCaptor.getValue()),
                any(HealthInfoRegistApiResponse.class));

        HealthInfoRegistApiRequest request = requestCaptor.getValue();
        assertAll(
                () -> assertEquals(1L, request.getSeqUserId()),
                () -> assertEquals(API_KEY, request.getApiKey()),
                () -> assertEquals(new BigDecimal(height), request.getHeight()),
                () -> assertEquals(new BigDecimal(weight), request.getWeight()));
    }

    /**
     * 登録対象のAPIキーと一致しない要求をエラー応答に変換し、計算と保存を行わない。
     *
     * @throws Exception
     *     MVCリクエストの実行に失敗した場合
     */
    @Test
    void rejectsAnotherApiKeyBeforeCalculationOrRegistration() throws Exception {
        var users = mock(DashboardUserService.class);
        var log = mock(ApiLogComponent.class);
        var calculator = mock(BasicHealthInfoCalcApiComponent.class);
        var create = mock(HealthInfoWriteService.class);
        var eligibleUser = new DashboardUserInfo();
        var keys = mock(HealthApiKeyMapper.class);
        when(keys.findExternalDigest(1L)).thenReturn(HexFormat.of().formatHex(HealthApiKeyDigest.of(API_KEY)));
        when(users.findApiUsableById(1L)).thenReturn(Optional.of(eligibleUser));
        var access = instantiateClass(getResolvableConstructor(HealthApiAccessServiceImpl.class),
                users, keys);
        var service =
                new HealthInfoRegistApiServiceImpl(access,
                        new HealthRegistrationServiceImpl(log,
                                new HealthMeasurementCalculator(null, calculator), create));
        var controller = new HealthInfoRegistApiController(
                new BeanValidator(validatorFactory.getValidator()), service);
        var handler = new RestApiExceptionHandler(new StaticMessageSource(),
                mock(SlackApiComponent.class));

        MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(handler)
                .setMessageConverters(new JacksonJsonHttpMessageConverter(JSON_MAPPER))
                .build()
                .perform(post("/api/1/healthinfo")
                        .header("Api-Key", "f".repeat(64))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"height":170.5,"weight":65.2}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.result").value("1"))
                .andExpect(jsonPath("$.error.code")
                        .value(ApiErrorCode.API_EXEC_ERROR.getOuterErrorCode()));

        verify(users).findApiUsableById(1L);
        verifyNoInteractions(log, calculator, create);
    }

    /**
     * 複数項目の入力が不正なら最初のエラーを既存形式で返し、登録サービスを呼び出さない。
     *
     * @throws Exception
     *     MVCリクエストの実行に失敗した場合
     */
    @Test
    void reportsFirstFieldErrorWithoutRegistering() throws Exception {
        var service = mock(HealthInfoRegistApiService.class);
        var validator = new BeanValidator(validatorFactory.getValidator());
        var controller = new HealthInfoRegistApiController(validator, service);
        var handler = new RestApiExceptionHandler(new StaticMessageSource(),
                mock(SlackApiComponent.class));

        MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(handler)
                .setMessageConverters(new JacksonJsonHttpMessageConverter(JSON_MAPPER))
                .build()
                .perform(post("/api/1/healthinfo")
                        .header("Api-Key", "short")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.result").value("1"))
                .andExpect(jsonPath("$.error.code").value("CW0017"))
                .andExpect(jsonPath("$.error.detail").value("heightが未設定です height="));

        verifyNoInteractions(service);
    }

    /**
     * 登録リクエストを JSON に変換しても、テストモードのフィールドが含まれないことを確認する。
     */
    @Test
    void omitsTestModeFromSerializedRequest() {
        HealthInfoRegistApiRequest request = new HealthInfoRegistApiRequest();
        request.setHeight(new BigDecimal("170.5"));
        request.setWeight(new BigDecimal("65.2"));

        JsonNode json = JSON_MAPPER.readTree(JSON_MAPPER.writeValueAsString(request));

        assertAll(
                () -> assertFalse(json.has("test_mode")),
                () -> assertFalse(json.has("testMode")));
    }
}
