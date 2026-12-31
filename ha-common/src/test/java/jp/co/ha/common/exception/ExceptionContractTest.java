package jp.co.ha.common.exception;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticMessageSource;

import jp.co.ha.common.log.Logger.LogLevel;

/**
 * 共通例外が外部エラーコード、詳細、原因を保持し、ログ用に変換されることを検証する。
 *
 * @version 1.0.0
 */
public class ExceptionContractTest {

    /** 業務層とAPI層から伝播する例外が原因とエラー詳細を保持することを確認する。 */
    @Test
    void preservesErrorDetailsOfCheckedAndUncheckedExceptions() {
        Exception cause = new IllegalArgumentException("bad input");
        BaseException api = new ApiException(CommonErrorCode.API_400_CONNECT_ERROR,
                "通信エラー", cause);
        BaseRuntimeException runtime = new SystemRuntimeException(
                CommonErrorCode.RUNTIME_ERROR, "実行エラー", cause);
        SystemException system = new SystemException(cause);

        assertSame(cause, api.getCause());
        assertEquals("通信エラー", api.getDetail());
        assertEquals("CE0035", api.getErrorCode().getOuterErrorCode());
        assertSame(cause, runtime.getCause());
        assertEquals("実行エラー", runtime.getDetail());
        assertSame(LogLevel.ERROR, runtime.getErrorCode().getLogLevel());
        assertSame(cause, system.getCause());
        assertSame(CommonErrorCode.UNEXPECTED_ERROR, system.getErrorCode());
        assertEquals("", system.getDetail());
    }

    /** 既知の例外を保持し、未知の例外にはメッセージ定義の文言を適用することを確認する。 */
    @Test
    void resolvesUnexpectedExceptionsAndRetainsKnownOnes() {
        StaticMessageSource source = new StaticMessageSource();
        source.addMessage("CE0002", Locale.getDefault(), "予期しないエラー");
        Handler handler = new Handler(source);

        var known = new SystemException(CommonErrorCode.DB_NO_DATA, "該当なし");
        assertSame(known, handler.getAppError(known));
        assertEquals("(CW0009)該当なし", handler.getLogErrorMessage(known));

        var runtime = new SystemRuntimeException(CommonErrorCode.VALIDATE_ERROR, "入力不正");
        assertSame(runtime, handler.getAppError(runtime));
        assertEquals("(CW0017)入力不正", handler.getLogErrorMessage(runtime));
        assertNull(runtime.getMessage());

        var unknown = new IllegalStateException("internal detail");
        BaseAppError mapped = handler.getAppError(unknown);
        assertSame(CommonErrorCode.UNEXPECTED_ERROR, mapped.getErrorCode());
        assertEquals("予期しないエラー", mapped.getDetail());
        assertEquals("(CE0002)予期しないエラー", handler.getLogErrorMessage(unknown));
    }

    /** 外部に公開する入力検証用のコードとログレベルを確認する。 */
    @Test
    void distinguishesValidationAndOperationalErrors() {
        BaseErrorCode required = ValidateErrorCode.of("REQUIRE");
        assertEquals("validate.message.NotEmpty", required.getOuterErrorCode());
        assertNull(required.getLogLevel());
        assertSame(LogLevel.WARN, CommonErrorCode.of("DB_NO_DATA").getLogLevel());
    }

    /**
     * 共通例外処理を個別に検証するための実装。
     *
     * @version 1.0.0
     */
    public static class Handler extends BaseExceptionHandler {

        /**
         * テスト用のメッセージソースを基底クラスに渡す。
         *
         * @param messageSource
         *     エラーコードのメッセージを供給するソース
         */
        public Handler(StaticMessageSource messageSource) {
            super(messageSource);
        }
    }
}
