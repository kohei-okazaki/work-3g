package jp.co.ha.root.type;

import jp.co.ha.common.type.BaseEnum;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

/**
 * RootAPI処理結果列挙体
 * <ul>
 * <li>0:正常終了</li>
 * <li>1:異常終了</li>
 * </ul>
 *
 * @version 1.0.0
 */
public enum RootApiResult implements BaseEnum {

    /** 正常終了 */
    SUCCESS("0"),
    /** 異常終了 */
    FAILURE("1");

    /** 管理者 API のレスポンスに出力する処理結果コード */
    private String value;

    /**
     * 列挙値を管理者 API のレスポンスで使う処理結果コードに関連付ける。
     *
     * @param value
     *     管理者 API の処理結果コード
     */
    private RootApiResult(String value) {
        this.value = value;
    }

    @Override
    public String getValue() {
        return this.value;
    }

    /**
     * 処理結果コードに対応する列挙値を検索する。
     *
     * @param value
     *     管理者 API の処理結果コード
     * @return 処理結果コードに対応する列挙値。一致する値がない場合は {@code null}
     */
    public static RootApiResult of(String value) {
        return BaseEnum.of(RootApiResult.class, value);
    }

    /**
     * 管理者 API の処理結果を JSON の文字列コードに変換する。
     *
     * @version 1.0.0
     */
    public static class RootApiResultSerializer extends ValueSerializer<RootApiResult> {

        @Override
        public void serialize(RootApiResult rootApiResult,
                tools.jackson.core.JsonGenerator gen,
                SerializationContext ctxt) throws JacksonException {
            gen.writeString(rootApiResult.getValue());
        }

    }

}
