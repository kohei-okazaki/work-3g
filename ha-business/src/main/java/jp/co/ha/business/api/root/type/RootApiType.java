package jp.co.ha.business.api.root.type;

import jp.co.ha.business.api.type.ApiNameType;
import jp.co.ha.common.type.BaseEnum;

/**
 * 管理者用API種別
 * <ul>
 * <li>{@linkplain #HEALTH_CHECK}：ヘルスチェックAPI</li>
 * </ul>
 *
 * @version 1.0.0
 */
public enum RootApiType implements BaseEnum {

    /** ヘルスチェックAPI */
    HEALTH_CHECK("healthcheck", ApiNameType.ROOT_API_HEALTH_CHECK);

    /** 管理者用APIの基底URLに付加するリクエストパス */
    private String value;
    /** API名 */
    private ApiNameType apiNameType;

    /**
     * 管理者用APIのリクエストパスと通信ログ上のAPI名を関連付ける。
     *
     * @param value
     *     管理者用APIの基底URLに付加するリクエストパス
     * @param apiNameType
     *     API名
     */
    private RootApiType(String value, ApiNameType apiNameType) {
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
     * 指定されたAPIの識別値から管理者用APIの種別を検索する。
     *
     * @param value
     *     検索するAPIの識別値
     * @return 一致する管理者用APIの種別。未定義のコードの場合は {@code null}
     * @see jp.co.ha.common.type.BaseEnum#of(Class, String)
     */
    public static RootApiType of(String value) {
        return BaseEnum.of(RootApiType.class, value);
    }

}
