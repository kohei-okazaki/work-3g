package jp.co.ha.common.type;

/**
 * 文字コードの列挙
 *
 * @version 1.0.0
 */
public enum Charset implements BaseEnum {

    /** Windowsの日本語コードページ932。 */
    MS_932("MS932"),
    /** UTF-8の文字コード。 */
    UTF_8("UTF-8"),
    /** Shift_JISの文字コード。 */
    SHIFT_JIS("Shift-JIS");

    /** エンコーダーやデコーダーへ渡す文字コード名。 */
    private String value;

    /**
     * エンコードやデコードに使用する文字コード名を設定する。
     *
     * @param value
     *     エンコードやデコードに渡す文字コード名
     */
    private Charset(String value) {
        this.value = value;
    }

    @Override
    public String getValue() {
        return this.value;
    }

    /**
     * 文字コード名に対応する列挙定数を検索する。
     *
     * @see jp.co.ha.common.type.BaseEnum#of(Class, String)
     * @param value
     *     値
     * @return 対応する列挙定数。未定義の場合は{@code null}
     */
    public static Charset of(String value) {
        return BaseEnum.of(Charset.class, value);
    }
}
