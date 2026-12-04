package jp.co.ha.common.type;

/**
 * アルゴリズム列挙
 *
 * @version 1.0.0
 */
public enum Algorithm implements BaseEnum {

    /** 共通鍵による暗号化と復号に使用するアルゴリズム。 */
    AES("AES"),
    /** 256ビットのハッシュ値を生成するアルゴリズム。 */
    SHA_256("SHA-256");

    /**
     * Javaの暗号処理で指定するアルゴリズム名を設定する。
     *
     * @param value
     *     Javaの暗号処理に渡すアルゴリズム名
     */
    private Algorithm(String value) {
        this.value = value;
    }

    /** Javaの暗号処理を初期化するときに渡すアルゴリズム名。 */
    private String value;

    @Override
    public String getValue() {
        return this.value;
    }

    /**
     * アルゴリズム名に対応する列挙定数を検索する。
     *
     * @see jp.co.ha.common.type.BaseEnum#of(Class, String)
     * @param value
     *     値
     * @return 対応する列挙定数。未定義の場合は{@code null}
     */
    public static Algorithm of(String value) {
        return BaseEnum.of(Algorithm.class, value);
    }
}
