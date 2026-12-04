package jp.co.ha.business.api.type;

import jp.co.ha.common.type.BaseEnum;

/**
 * API名の列挙体
 *
 * @version 1.0.0
 */
public enum ApiNameType implements BaseEnum {

    /** 健康情報登録API */
    HEALTH_INFO_REGIST("健康管理API:健康情報登録API"),
    /** 健康情報照会API */
    HEALTH_INFO_REFERENCE("健康管理API:健康情報照会API"),
    /** ヘルスチェックAPI */
    HEALTH_CHECK("健康管理API:ヘルスチェックAPI"),

    /** 計算API:ヘルスチェックAPI */
    NODE_API_HEALTH_CHECK("Node API:ヘルスチェックAPI"),
    /** 計算API:基礎健康情報計算API */
    NODE_API_BASIC("Node API:基礎健康情報計算API"),
    /** 計算API:カロリー計算API */
    NODE_API_CALORIE("Node API:カロリー計算API"),
    /** 計算API: 肺活量計算API */
    NODE_API_BREATHING_CAPACITY("Node API:肺活量計算API"),

    /** 管理者用API:ヘルスチェックAPI */
    ROOT_API_HEALTH_CHECK("Root API:ヘルスチェックAPI"),

    /** TrackAPI:健康情報連携API */
    TRACK_API_MIGRATE_HEALTH_INFO("Track API:健康情報連携API"),
    /** TrackAPI:API通信ログ取得API */
    TRACK_API_API_LOG_GET("TrackAPI:API通信ログ取得API");

    /** API通信ログで呼び出し先の識別に使う名称 */
    private String value;

    /**
     * 通信ログで呼び出し先を識別できるようAPI名を保持する。
     *
     * @param value
     *     API通信ログで呼び出し先の識別に使う名称
     */
    private ApiNameType(String value) {
        this.value = value;
    }

    @Override
    public String getValue() {
        return this.value;
    }

    /**
     * 指定されたAPI名の識別値から通信ログに記録するAPI名を検索する。
     *
     * @param value
     *     検索するAPI名の識別値
     * @return 一致する通信ログに記録するAPI名。未定義のコードの場合は {@code null}
     * @see jp.co.ha.common.type.BaseEnum#of(Class, String)
     */
    public static ApiNameType of(String value) {
        return BaseEnum.of(ApiNameType.class, value);
    }

}
