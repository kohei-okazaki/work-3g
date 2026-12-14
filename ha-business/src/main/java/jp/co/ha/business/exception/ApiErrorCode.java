package jp.co.ha.business.exception;

import static jp.co.ha.common.log.Logger.LogLevel.WARN;

import jp.co.ha.common.exception.BaseErrorCode;
import jp.co.ha.common.log.Logger.LogLevel;
import jp.co.ha.common.type.BaseEnum;

/**
 * APIのエラーコード列挙<br>
 * apiErrorCode.propertiesと一致させること
 *
 * @version 1.0.0
 */
public enum ApiErrorCode implements BaseErrorCode, BaseEnum {

    /* ERROR */
    /** API実行時エラー */
    API_EXEC_ERROR("API_EXEC_ERROR", "AE0018", WARN),

    /* WARN */
    /** API必須エラー */
    API_REQUIRE("API_REQUIRE", "AW0019", WARN),
    /** リクエスト種別エラー */
    REQUEST_TYPE_INVALID("REQUEST_TYPE_INVALID", "AW0020", WARN),

    ;

    /**
     * 健康管理APIのエラーに対し、内部コードと外部向けのコードをログレベルに関連付ける。
     *
     * @param value
     *     内部処理でエラーを識別するコード
     * @param outerErrorCode
     *     ErrorCode(外部用)
     * @param logLevel
     *     ログレベル
     */
    private ApiErrorCode(String value, String outerErrorCode, LogLevel logLevel) {
        this.value = value;
        this.outerErrorCode = outerErrorCode;
        this.logLevel = logLevel;
    }

    /** APIエラーを内部で識別するコード */
    private String value;
    /** ErrorCode(外部用) */
    private String outerErrorCode;
    /** ログレベル */
    private LogLevel logLevel;

    @Override
    public String getValue() {
        return this.value;
    }

    @Override
    public String getOuterErrorCode() {
        return this.outerErrorCode;
    }

    @Override
    public LogLevel getLogLevel() {
        return this.logLevel;
    }

    /**
     * 指定された内部エラーコードからAPIエラーを検索する。
     *
     * @param value
     *     検索する内部エラーコード
     * @return 一致するAPIエラー。未定義のコードの場合は {@code null}
     * @see jp.co.ha.common.type.BaseEnum#of(Class, String)
     */
    public static ApiErrorCode of(String value) {
        return BaseEnum.of(ApiErrorCode.class, value);
    }
}
