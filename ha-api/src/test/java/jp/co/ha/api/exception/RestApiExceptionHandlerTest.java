package jp.co.ha.api.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import jp.co.ha.api.healthinfo.controller.HealthInfoReferenceApiController;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.ResultType;
import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.common.exception.ApiException;
import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.validator.BeanValidator;

/**
 * API例外をクライアント向けのエラー応答に変換し、通知することを検証する。
 *
 * @version 1.0.0
 */
public class RestApiExceptionHandlerTest {

    /** このテストの検証に使うファクトリー。 */
    private ValidatorFactory validatorFactory = Validation.buildDefaultValidatorFactory();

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
        SlackApiComponent slack = mock(SlackApiComponent.class);
        ApiException failure = new ApiException(CommonErrorCode.VALIDATE_ERROR, "入力値が不正です");
        var result = handler(slack).handleException(failure);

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
        MockMvcBuilders.standaloneSetup(new HealthInfoReferenceApiController(new BeanValidator(validatorFactory.getValidator()), null))
                .setControllerAdvice(handler(mock(SlackApiComponent.class)))
                .build()
                .perform(get("/api/4/healthinfo/invalid").header("Api-Key", "a".repeat(64)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.result").value("1"))
                .andExpect(jsonPath("$.error.code")
                        .value(CommonErrorCode.VALIDATE_ERROR.getOuterErrorCode()));
    }

    /**
     * 外部通知を置き換えた例外ハンドラーを生成する。
     *
     * @param slack
     *     通知を観測するモック
     * @return MVCテストにも登録できる例外ハンドラー
     */
    private RestApiExceptionHandler handler(SlackApiComponent slack) {
        RestApiExceptionHandler handler = new RestApiExceptionHandler(new StaticMessageSource(), slack);
        return handler;
    }
}
