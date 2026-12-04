package jp.co.ha.common.type;

/**
 * 共通フラグ値列挙
 *
 * @version 1.0.0
 */
public enum CommonFlag implements BaseEnum {

    /** 真 */
    TRUE("1", true),
    /** 偽 */
    FALSE("0", false);

    /**
     * データ交換用のコードとアプリケーションが扱う真偽値を対応付ける。
     *
     * @param value
     *     外部とのデータ交換で用いるフラグのコード
     * @param bool
     *     真偽値
     */
    private CommonFlag(String value, boolean bool) {
        this.value = value;
        this.bool = bool;
    }

    /** 外部とのデータ交換に用いるフラグのコード。 */
    private String value;
    /** 外部とのデータ交換に用いるフラグのコードに対応する真偽値。 */
    private boolean bool;

    @Override
    public String getValue() {
        return this.value;
    }

    /**
     * フラグをアプリケーションが扱う真偽値に変換する。
     *
     * @return フラグのコードに対応する真偽値
     */
    public boolean get() {
        return bool;
    }

    /**
     * フラグのコードに対応する列挙定数を検索する。
     *
     * @see jp.co.ha.common.type.BaseEnum#of(Class, String)
     * @param value
     *     値
     * @return 対応する列挙定数。未定義の場合は{@code null}
     */
    public static CommonFlag of(String value) {
        return BaseEnum.of(CommonFlag.class, value);
    }
}
