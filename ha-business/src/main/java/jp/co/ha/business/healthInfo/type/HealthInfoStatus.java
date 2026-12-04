package jp.co.ha.business.healthInfo.type;

import jp.co.ha.common.type.BaseEnum;

/**
 * 健康情報ステータスの列挙<br>
 * <ul>
 * <li>10:減少</li>
 * <li>20:変化なし</li>
 * <li>30:増加</li>
 * </ul>
 *
 * @version 1.0.0
 */
public enum HealthInfoStatus implements BaseEnum {

    /** 10:減少 */
    DOWN("10"),
    /** 20:変化なし */
    EVEN("20"),
    /** 30:増加 */
    INCREASE("30");

    /** 前回の登録値からの体重増減を表すコード */
    private String value;

    /**
     * 前回の登録値からの体重増減を表すコードを保持する。
     *
     * @param value
     *     前回の登録値からの体重増減を表すコード
     */
    private HealthInfoStatus(String value) {
        this.value = value;
    }

    @Override
    public String getValue() {
        return value;
    }

    /**
     * 指定された増減区分のコードから前回値からの体重の増減区分を検索する。
     *
     * @param value
     *     検索する増減区分のコード
     * @return 一致する前回値からの体重の増減区分。未定義のコードの場合は {@code null}
     * @see jp.co.ha.common.type.BaseEnum#of(Class, String)
     */
    public static HealthInfoStatus of(String value) {
        return BaseEnum.of(HealthInfoStatus.class, value);
    }

}
