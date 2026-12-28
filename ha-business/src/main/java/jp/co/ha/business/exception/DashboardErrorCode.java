package jp.co.ha.business.exception;

import static jp.co.ha.common.log.Logger.LogLevel.WARN;

import jp.co.ha.common.exception.BaseErrorCode;
import jp.co.ha.common.log.Logger.LogLevel;
import jp.co.ha.common.type.BaseEnum;

/**
 * ダッシュボードのエラーコード列挙<br>
 * dashboardErrorCode.propertiesと一致させること
 *
 * @version 1.0.0
 */
public enum DashboardErrorCode implements BaseErrorCode, BaseEnum {

    /* ERROR */

    /* WARN */
    /** ユーザ存在チェックエラー */
    DASHBOARD_USER_ILLEGAL("ACCOUNT_ILLEGAL", "DW0021", WARN),
    /** ユーザ削除済エラー */
    DASHBOARD_USER_DELETE("ACCOUNT_DELETE", "DW0022", WARN),
    /** ユーザ存在エラー */
    DASHBOARD_USER_EXIST("ACCOUNT_EXIST", "DW0023", WARN),
    /** ユーザ不一致エラー */
    DASHBOARD_USER_INVALID_PASSWORD("ACCOUNT_INVALID_PASSWORD", "DW0024", WARN),
    /** ユーザ有効期限エラー */
    DASHBOARD_USER_EXPIRED("ACCOUNT_EXPIRED", "DW0025", WARN),
    /** 不正リクエストエラー */
    ILLEGAL_ACCESS_ERROR("ILLEGAL_ACCESS_ERROR", "DW0026", WARN),
    /** 多重送信エラー */
    MULTI_SUBMIT_ERROR("MULTI_SUBMIT_ERROR", "DW0031", WARN),

    ;

    /**
     * ダッシュボードのエラーに対し、内部コードと外部向けのコードをログレベルに関連付ける。
     *
     * @param value
     *     内部処理でエラーを識別するコード
     * @param outerErrorCode
     *     ErrorCode(外部用)
     * @param logLevel
     *     ログレベル
     */
    private DashboardErrorCode(String value, String outerErrorCode, LogLevel logLevel) {
        this.value = value;
        this.outerErrorCode = outerErrorCode;
        this.logLevel = logLevel;
    }

    /** ダッシュボードのエラーを内部で識別するコード */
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
     * 指定された内部エラーコードからダッシュボードのエラーを検索する。
     *
     * @param value
     *     検索する内部エラーコード
     * @return 一致するダッシュボードのエラー。未定義のコードの場合は {@code null}
     * @see jp.co.ha.common.type.BaseEnum#of(Class, String)
     */
    public static DashboardErrorCode of(String value) {
        return BaseEnum.of(DashboardErrorCode.class, value);
    }
}
