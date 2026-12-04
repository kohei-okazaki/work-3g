package jp.co.ha.common.exception;

import jp.co.ha.common.log.Logger.LogLevel;
import jp.co.ha.common.type.BaseEnum;

/**
 * 妥当性チェック時に発生するエラーコードの列挙<br>
 * validateErrorCode.properties
 *
 * @version 1.0.0
 */
public enum ValidateErrorCode implements BaseErrorCode, BaseEnum {

    /** 必須 */
    REQUIRE("REQUIRE", "validate.message.NotEmpty"),
    /** 桁数超過 */
    LENGTH_OVER("LENGTH_OVER", "validate.message.LengthOver"),
    /** 桁数不足 */
    LENGTH_LACK("LENGTH_LACK", "validate.message.LengthLack"),
    /** 属性不一致 */
    TYPE_ERROR("TYPE_ERROR", "validate.message.TypeError"),
    /** 日付超過 */
    DATE_OVER("DATE_OVER", "validate.message.DateOver");

    /**
     * 入力検証エラーの内部識別子と外部向けコードを設定する。
     *
     * @param value
     *     入力検証エラーを内部で識別するコード
     * @param outerErrorCode
     *     ErrorCode(外部用)
     */
    private ValidateErrorCode(String value, String outerErrorCode) {
        this.value = value;
        this.outerErrorCode = outerErrorCode;
    }

    /** 入力検証エラーを内部で識別するコード。 */
    private String value;
    /** ErrorCode(外部用) */
    private String outerErrorCode;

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
        return null;
    }

    /**
     * 入力検証エラーの内部コードに対応する列挙定数を検索する。
     *
     * @see jp.co.ha.common.type.BaseEnum#of(Class, String)
     * @param value
     *     値
     * @return 対応する列挙定数。未定義の場合は{@code null}
     */
    public static ValidateErrorCode of(String value) {
        return BaseEnum.of(ValidateErrorCode.class, value);
    }
}
