package jp.co.ha.business.exception;

import static jp.co.ha.common.log.Logger.LogLevel.ERROR;
import static jp.co.ha.common.log.Logger.LogLevel.WARN;

import jp.co.ha.common.exception.BaseErrorCode;
import jp.co.ha.common.log.Logger.LogLevel;
import jp.co.ha.common.type.BaseEnum;

/**
 * ビジネスのエラーコード列挙<br>
 * businessErrorCode.propertiesと一致させること
 *
 * @version 1.0.0
 */
public enum BusinessErrorCode implements BaseErrorCode, BaseEnum {

    /* ERROR */
    /** ユーザ作成エラー */
    USER_REGIST_ERROR("USER_REGIST_ERROR", "BE0030", ERROR),
    /** 基礎健康情報計算API接続エラー */
    BASIC_API_CONNECT_ERROR("BASIC_API_CONNECT_ERROR", "BE0032", ERROR),
    /** カロリー計算API接続エラー */
    CALORIE_API_CONNECT_ERROR("CALORIE_API_CONNECT_ERROR", "BE0033", ERROR),
    /** 肺活量計算API接続エラー */
    BREATHING_API_CONNECT_ERROR("BREATHING_API_CONNECT_ERROR", "BE0037", ERROR),
    /** 健康情報登録API接続エラー */
    HEALTH_INFO_REGIST_API_CONNECT_ERROR("HEALTH_INFO_REGIST_API_CONNECT_ERROR", "BE0039",
            ERROR),
    /** ユーザ更新エラー */
    USER_UPDATE_ERROR("USER_UPDATE_ERROR", "BE0045", ERROR),
    /** ヘルスチェックエラー */
    HEALTH_CHECK_ERROR("HEALTH_CHECK_ERROR", "BE0048", ERROR),
    /** 登録・更新の両方に共通する書き込みまたはコミットの失敗 */
    USER_WRITE_ERROR("USER_WRITE_ERROR", "BE0051", ERROR),

    /* WARN */
    /** AI健康分析の本人または全体の日次回数上限 */
    AI_HEALTH_DAILY_LIMIT("AI_HEALTH_DAILY_LIMIT", "BW0052", WARN),
    /** AI健康分析の月間予算超過 */
    AI_HEALTH_MONTHLY_BUDGET("AI_HEALTH_MONTHLY_BUDGET", "BW0053", WARN),
    /** AI健康分析の受付を取り消す利用枠の予約拒否 */
    AI_HEALTH_RESERVATION_REJECTED("AI_HEALTH_RESERVATION_REJECTED", "BW0054", WARN);

    /**
     * 業務エラーの内部識別子と外部向けのコードをログレベルに関連付ける。
     *
     * @param value
     *     内部処理で業務エラーを識別するコード
     * @param outerErrorCode
     *     ErrorCode(外部用)
     * @param logLevel
     *     ログレベル
     */
    private BusinessErrorCode(String value, String outerErrorCode, LogLevel logLevel) {
        this.value = value;
        this.outerErrorCode = outerErrorCode;
        this.logLevel = logLevel;
    }

    /** 内部処理で業務エラーを識別するコード */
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
     * 指定した内部エラーコードを業務エラーの定義から検索する。
     *
     * @param value
     *     検索する内部エラーコード
     * @return 対応する業務エラーコード。未定義の場合は {@code null}
     * @see jp.co.ha.common.type.BaseEnum#of(Class, String)
     */
    public static BusinessErrorCode of(String value) {
        return BaseEnum.of(BusinessErrorCode.class, value);
    }
}
