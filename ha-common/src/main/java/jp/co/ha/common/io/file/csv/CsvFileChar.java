package jp.co.ha.common.io.file.csv;

import jp.co.ha.common.type.BaseEnum;

/**
 * CSVファイル囲い文字列挙
 *
 * @version 1.0.0
 */
public enum CsvFileChar implements BaseEnum {

    /** シングルクォート */
    SINGLE_QUOTE("\'"),
    /** ダブルクォート */
    DOUBLE_QUOTE("\"");

    /** CSVを出力するときに各項目を囲む文字。 */
    private String value;

    /**
     * CSVの項目を囲む引用符を設定する。
     *
     * @param value
     *     CSVの出力項目を囲む文字
     */
    private CsvFileChar(String value) {
        this.value = value;
    }

    @Override
    public String getValue() {
        return this.value;
    }

    /**
     * CSVの項目を囲む文字に対応する列挙定数を検索する。
     *
     * @param value
     *     検索対象の囲み文字
     * @return 対応する列挙定数。未定義の場合は{@code null}
     * @see jp.co.ha.common.type.BaseEnum#of(Class, String)
     */
    public static CsvFileChar of(String value) {
        return BaseEnum.of(CsvFileChar.class, value);
    }
}
