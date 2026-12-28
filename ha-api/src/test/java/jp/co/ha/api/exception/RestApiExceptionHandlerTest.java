package jp.co.ha.api.exception;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.stream.Stream;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import jp.co.ha.api.healthinfo.controller.HealthInfoReferenceApiController;
import jp.co.ha.api.healthinfo.controller.HealthInfoRegistApiController;
import jp.co.ha.api.healthinfo.service.HealthInfoReferenceApiService;
import jp.co.ha.api.healthinfo.service.HealthInfoRegistApiService;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.ResultType;
import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.exception.ApiErrorCode;
import jp.co.ha.common.exception.ApiException;
import jp.co.ha.common.exception.BaseErrorCode;
import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.log.Logger.LogLevel;
import jp.co.ha.common.validator.BeanValidator;

import tools.jackson.core.JacksonException;
import tools.jackson.core.exc.StreamReadException;
import tools.jackson.databind.exc.InvalidFormatException;

/**
 * API例外をクライアント向けのエラー応答に変換し、通知することを検証する。
 *
 * @version 1.0.0
 */
public class RestApiExceptionHandlerTest {

    /** このテストの検証に使うファクトリー。 */
    private ValidatorFactory validatorFactory = Validation.buildDefaultValidatorFactory();
    /** 異常な入力で照会処理に進まないことを確認する。 */
    private HealthInfoReferenceApiService healthInfoReferenceApiService = mock(HealthInfoReferenceApiService.class);
    /** 不正なリクエストによる登録を検出する。 */
    private HealthInfoRegistApiService healthInfoRegistApiService = mock(HealthInfoRegistApiService.class);
    /** 外部送信を行わずに通知内容を検証する。 */
    private SlackApiComponent slack = mock(SlackApiComponent.class);

    /** テスト実行後にバリデーションのリソースを解放する。 */
    @AfterEach
    void closeValidatorFactory() {
        validatorFactory.close();
    }

    /**
     * アプリ例外の公開コードと詳細を保って失敗結果に変換することを確認する。
     */
    @Test
    void preservesKnownErrorCodeAndNotifiesSlack() {
        ApiException failure = new ApiException(CommonErrorCode.VALIDATE_ERROR,
                "入力値が不正です");
        var response = handler().handleException(failure);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        var result = response.getBody();
        assertNotNull(result);

        String code = CommonErrorCode.VALIDATE_ERROR.getOuterErrorCode();
        assertEquals(ResultType.FAILURE, result.getResultType());
        assertEquals(code, result.getErrorInfo().getOuterErrorCode());
        assertEquals("入力値が不正です", result.getErrorInfo().getDetail());
        verify(slack).send(ContentType.API, "(" + code + ")入力値が不正です");
        verify(slack).sendError(ContentType.API, failure);
    }

    /**
     * 数値に変換できないパス変数を検証エラーのJSONとHTTP 400に変換することを確認する。
     *
     * @throws Exception
     *     MVCリクエストの実行に失敗した場合
     */
    @Test
    void returnsValidationErrorForMalformedPathId() throws Exception {
        assertError(mvc().perform(get("/api/4/healthinfo/invalid")
                .header("Api-Key", "a".repeat(64))), "CW0017",
                "リクエストパラメータが不正です。 パラメータ名:seq_health_info_id, 値=invalid");
        verifyNoInteractions(healthInfoReferenceApiService);
    }

    /**
     * JSON例外の種類に応じて応答と通知の詳細が切り替わることを確認する。
     *
     * @param failure
     *     共通処理で捕捉する例外
     * @param code
     *     公開エラーコード
     * @param detail
     *     公開メッセージ
     * @throws Exception
     *     MVCリクエストの実行に失敗した場合
     */
    @ParameterizedTest
    @MethodSource("jsonErrors")
    void mapsDirectJsonExceptions(JacksonException failure, String code, String detail)
            throws Exception {
        doThrow(failure).when(healthInfoRegistApiService).execute(any(), any());
        assertError(register("{\"height\":170,\"weight\":60}"), code, detail);
        verify(slack).send(ContentType.API, "(" + code + ")" + detail);
        verify(slack).sendError(ContentType.API, failure);
    }

    /**
     * 本文の欠落・構文不正・型不正は受信時の一般エラーになり、登録を行わない。
     *
     * @param body
     *     読み取れないリクエスト本文
     * @throws Exception
     *     MVCリクエストの実行に失敗した場合
     */
    @ParameterizedTest
    @ValueSource(strings = { "", "{", "{\"height\":\"invalid\",\"weight\":60}",
            "{\"height\":true,\"weight\":60}", "{\"height\":170,\"weight\":[]}",
            "{\"height\":{},\"weight\":60}" })
    void rejectsUnreadableBody(String body) throws Exception {
        assertError(register(body), "CE0002", "予期せぬエラーが発生しました");
        verifyNoInteractions(healthInfoRegistApiService);
    }

    /**
     * 計測値の欠落と、数値変換後に負数や指数表記になる入力を区別して登録前に拒否する。
     *
     * @param body
     *     登録要求のJSON
     * @param detail
     *     違反した項目とその値を示すエラー詳細
     * @throws Exception
     *     MVCリクエストの実行に失敗した場合
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            {"height":null,"weight":65}      | heightが未設定です height=
            {"height":170,"weight":null}     | weightが未設定です weight=
            {"height":170,"weight":""}       | weightが未設定です weight=
            {"height":170,"weight":"   "}    | weightが未設定です weight=
            {"height":-1,"weight":65}        | heightが数値でありません height=-1
            {"height":170,"weight":0.0000001}| weightが数値でありません weight=1E-7
            """)
    void rejectsInvalidMeasurements(String body, String detail) throws Exception {
        assertError(register(body), "CW0017", detail);
        verifyNoInteractions(healthInfoRegistApiService);
    }

    /**
     * 必須ヘッダーの欠落を共通の一般エラーに変換することを確認する。
     *
     * @throws Exception
     *     MVCリクエストの実行に失敗した場合
     */
    @Test
    void handlesMissingHeader() throws Exception {
        assertError(mvc().perform(get("/api/4/healthinfo/17")), "CE0002",
                "予期せぬエラーが発生しました");
        verifyNoInteractions(healthInfoReferenceApiService);
    }

    /**
     * 利用判定で拒否された場合は登録・照会を実行せず、判定時のエラーを返す。
     *
     * @throws Exception
     *     MVCリクエストの実行またはサービス呼び出しの検証に失敗した場合
     */
    @Test
    void stopsBeforeExecutionWhenAccessDenied() throws Exception {
        String detail = "このユーザはAPIを実行できません。seq_user_id=4";
        doThrow(new ApiException(ApiErrorCode.API_EXEC_ERROR, detail))
                .when(healthInfoRegistApiService).checkRequest(any());
        doThrow(new ApiException(ApiErrorCode.API_EXEC_ERROR, detail))
                .when(healthInfoReferenceApiService).checkRequest(any());

        assertError(register("{\"height\":170,\"weight\":60}"), "AE0018", detail);
        assertError(mvc().perform(get("/api/4/healthinfo/17").header("Api-Key", "a".repeat(64))),
                "AE0018", detail);
        verify(healthInfoRegistApiService, never()).execute(any(), any());
        verify(healthInfoReferenceApiService, never()).execute(any(), any());
    }

    /**
     * 照会中の内部例外とその原因は外部応答に含めず、通知先にだけ例外を渡す。
     *
     * @throws Exception
     *     MVCリクエストの実行に失敗した場合
     */
    @Test
    void hidesUnexpectedFailureDetails() throws Exception {
        var failure = new IllegalStateException("internal-only",
                new RuntimeException("private-cause"));
        doThrow(failure).when(healthInfoReferenceApiService).execute(any(), any());
        assertError(
                mvc().perform(
                        get("/api/4/healthinfo/17").header("Api-Key", "a".repeat(64))),
                "CE0002", "予期せぬエラーが発生しました");
        verify(slack).sendError(ContentType.API, failure);
    }

    /**
     * 警告・エラー以外のログレベルでも公開情報を保持することを確認する。
     */
    @Test
    void preservesErrorWithoutWarningOrErrorLogging() {
        BaseErrorCode code = mock(BaseErrorCode.class);
        when(code.getLogLevel()).thenReturn(LogLevel.INFO);
        when(code.getOuterErrorCode()).thenReturn("TEST01");
        var response = handler().handleException(new ApiException(code, "テスト用の詳細"));
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        var result = response.getBody();
        assertNotNull(result);
        assertEquals(ResultType.FAILURE, result.getResultType());
        assertEquals("TEST01", result.getErrorInfo().getOuterErrorCode());
        assertEquals("テスト用の詳細", result.getErrorInfo().getDetail());
    }

    /**
     * 共通処理に直接渡るJSON例外と公開用のエラー情報を組み合わせる。
     *
     * @return 例外、公開コード、詳細の組
     */
    private static Stream<Arguments> jsonErrors() {
        InvalidFormatException format = mock(InvalidFormatException.class);
        when(format.getValue()).thenReturn("abc");
        return Stream.of(
                Arguments.of(format, "CW0010", "abcはリクエスト形式エラーです"),
                Arguments.of(mock(StreamReadException.class), "CW0012", "JSON形式ではありません"),
                Arguments.of(mock(JacksonException.class), "CW0012", "JSON生成処理が失敗しました"));
    }

    /**
     * 公開項目以外に内部情報が追加されていないことも含めてエラー応答を検証する。
     *
     * @param result
     *     MVCの実行結果
     * @param code
     *     公開エラーコード
     * @param detail
     *     公開メッセージ
     * @throws Exception
     *     応答を検証できない場合
     */
    private void assertError(ResultActions result, String code, String detail)
            throws Exception {
        result.andExpect(status().isBadRequest())
                .andExpect(
                        content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("""
                        {"result":"1","error":{"code":"%s","detail":"%s"}}
                        """.formatted(code, detail), JsonCompareMode.STRICT));
    }

    /**
     * 共通のヘッダーで登録要求を実行する。
     *
     * @param body
     *     登録要求の本文
     * @return MVCの実行結果
     * @throws Exception
     *     MVCリクエストの実行に失敗した場合
     */
    private ResultActions register(String body) throws Exception {
        return mvc().perform(post("/api/4/healthinfo").header("Api-Key", "a".repeat(64))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    /**
     * 登録と照会の両方に共通例外処理を適用する。
     *
     * @return 入力検証を含むMVCテスト環境
     */
    private MockMvc mvc() {
        var validator = new BeanValidator(validatorFactory.getValidator());
        return MockMvcBuilders.standaloneSetup(
                new HealthInfoReferenceApiController(validator, healthInfoReferenceApiService),
                new HealthInfoRegistApiController(validator, healthInfoRegistApiService))
                .setControllerAdvice(handler()).build();
    }

    /**
     * 共通エラーメッセージを読み込む例外ハンドラーを生成する。
     *
     * @return MVCテストにも登録できる例外ハンドラー
     */
    private RestApiExceptionHandler handler() {
        var messages = new ResourceBundleMessageSource();
        messages.setBasename("commonErrorCode");
        return new RestApiExceptionHandler(messages, slack);
    }
}
