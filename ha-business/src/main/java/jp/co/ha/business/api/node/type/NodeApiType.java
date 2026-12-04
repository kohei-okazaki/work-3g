package jp.co.ha.business.api.node.type;

import jp.co.ha.business.api.type.ApiNameType;
import jp.co.ha.common.type.BaseEnum;

/**
 * API種別<br>
 * <ul>
 * <li>{@linkplain #BASIC}：基礎健康情報計算API</li>
 * <li>{@linkplain #CALORIE}：カロリー計算API</li>
 * <li>{@linkplain #BREATHING_CAPACITY}：肺活量計算API</li>
 * <li>{@linkplain #HEALTH_CHECK}：ヘルスチェックAPI</li>
 * </ul>
 *
 * @version 1.0.0
 */
public enum NodeApiType implements BaseEnum {

    /** 基礎健康情報計算API */
    BASIC("basic", ApiNameType.NODE_API_BASIC),
    /** カロリー計算API */
    CALORIE("calorie", ApiNameType.NODE_API_CALORIE),
    /** 肺活量計算API */
    BREATHING_CAPACITY("breathing_capacity", ApiNameType.NODE_API_BREATHING_CAPACITY),
    /** ヘルスチェックAPI */
    @Deprecated
    HEALTH_CHECK("healthcheck", ApiNameType.NODE_API_HEALTH_CHECK);

    /** 計算APIの基底URLに付加するリクエストパス */
    private String value;
    /** API名 */
    private ApiNameType apiNameType;

    /**
     * 計算APIのリクエストパスと通信ログ上のAPI名を関連付ける。
     *
     * @param value
     *     計算APIの基底URLに付加するリクエストパス
     * @param apiNameType
     *     API名
     */
    private NodeApiType(String value, ApiNameType apiNameType) {
        this.value = value;
        this.apiNameType = apiNameType;
    }

    @Override
    public String getValue() {
        return this.value;
    }

    /**
     * API名を返す
     *
     * @return 通信ログでAPIを識別する種別
     */
    public ApiNameType getApiNameType() {
        return apiNameType;
    }

    /**
     * 指定されたAPIの識別値からNode APIの種別を検索する。
     *
     * @param value
     *     検索するAPIの識別値
     * @return 一致するNode APIの種別。未定義のコードの場合は {@code null}
     * @see jp.co.ha.common.type.BaseEnum#of(Class, String)
     */
    public static NodeApiType of(String value) {
        return BaseEnum.of(NodeApiType.class, value);
    }
}
