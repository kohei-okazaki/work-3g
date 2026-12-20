package jp.co.ha.business.user.type;

import jp.co.ha.business.user.type.RootRoleType.RootRoleTypeDeserializer;
import jp.co.ha.common.type.BaseEnum;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 管理者サイトユーザ権限の列挙体
 * <ul>
 * <li>00:管理者権限</li>
 * <li>01:照会権限</li>
 * <li>02:作成権限</li>
 * </ul>
 *
 * @version 1.0.0
 */
@JsonDeserialize(using = RootRoleTypeDeserializer.class)
public enum RootRoleType implements BaseEnum {

    /** 管理者権限 */
    ADMIN("00"),
    /** 照会権限 */
    REF("01"),
    /** 作成権限 */
    ENTRY("02");

    /** 管理者 API で権限区分を表すコード */
    private String value;

    /**
     * 管理者の権限区分を API で扱うコードに関連付ける。
     *
     * @param value
     *     管理者の権限コード
     */
    private RootRoleType(String value) {
        this.value = value;
    }

    @Override
    public String getValue() {
        return this.value;
    }

    /**
     * 管理者の権限コードに対応する列挙値を検索する。
     *
     * @param value
     *     管理者の権限コード
     * @return 管理者の権限コードに対応する列挙値。一致する値がない場合は {@code null}
     */
    public static RootRoleType of(String value) {
        return BaseEnum.of(RootRoleType.class, value);
    }

    /**
     * JSON の文字列で指定された管理者の権限コードを列挙値に変換する。
     *
     * @version 1.0.0
     */
    public static class RootRoleTypeDeserializer extends ValueDeserializer<RootRoleType> {

        @Override
        public RootRoleType deserialize(JsonParser parser, DeserializationContext ctxt)
                throws JacksonException {
            return RootRoleType.of(parser.getValueAsString());
        }

    }

}
